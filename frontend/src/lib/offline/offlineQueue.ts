import { AxiosError } from "axios";
import { ApiRequestError } from "../api/client";
import { syncApi } from "../api/sync";
import type { SyncBatchRequest, SyncBatchResponse, SyncOperationType } from "../api/types";
import { getAccessToken } from "../auth/tokenStorage";
import { newClientUuid } from "../uuid";

/**
 * Persistent offline queue for the four field-logged creates the backend's
 * /sync/batch endpoint accepts (shifts, fuel/charge entries, expenses).
 *
 * A create that fails because the network never reached the server (or a
 * gateway in front of it returned 502/503/504 with no API error body) is
 * stored in localStorage and replayed through /sync/batch when connectivity
 * returns. The payload's own clientUuid is the idempotency key on both the
 * original endpoint and the sync endpoint, so a create that actually landed
 * before the connection dropped replays as the same row, never a duplicate.
 * Validation/auth/business errors are never queued - the server saw and
 * rejected those, and replaying them would just fail again.
 */

const STORAGE_KEY = "tripmeter.offlineQueue.v1";
const MAX_BATCH_SIZE = 200; // backend SyncService cap

export interface QueuedOperation {
  clientOperationId: string;
  type: SyncOperationType;
  payload: Record<string, unknown>;
  /** Rider who queued it - a different rider signing in must never flush it. */
  ownerId: string | null;
  queuedAt: string;
  attempts: number;
  lastError: string | null;
}

export interface QueueStorage {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

export type SendBatch = (body: SyncBatchRequest) => Promise<SyncBatchResponse>;

export interface FlushResult {
  applied: number;
  failed: number;
  remaining: number;
}

export type CreateResult<T> = { queued: false; data: T } | { queued: true; data: null };

function browserStorage(): QueueStorage | null {
  try {
    return typeof localStorage === "undefined" ? null : localStorage;
  } catch {
    return null; // storage blocked (private mode etc.) - queue degrades to in-memory
  }
}

/** Rider id from the JWT subject, used only to scope the queue to its owner. */
export function currentRiderId(): string | null {
  const token = getAccessToken();
  if (!token) return null;
  try {
    const payload = token.split(".")[1];
    if (!payload) return null;
    const json = atob(payload.replace(/-/g, "+").replace(/_/g, "/"));
    const claims = JSON.parse(json) as { sub?: unknown };
    return typeof claims.sub === "string" ? claims.sub : null;
  } catch {
    return null;
  }
}

/**
 * True only when the request plausibly never got a business answer from the
 * backend: no response at all (offline, DNS, connection reset, timeout), or a
 * gateway 502/503/504 whose body is not one of our API errors. Anything the
 * backend itself answered (ApiRequestError - validation, auth, business,
 * even a 500) is not queueable.
 */
export function isNetworkError(error: unknown): boolean {
  if (error instanceof ApiRequestError) return false;
  if (error instanceof AxiosError) {
    if (!error.response) return true;
    const { status, data } = error.response;
    const isApiErrorBody =
      data !== null && typeof data === "object" && "code" in (data as Record<string, unknown>);
    return [502, 503, 504].includes(status) && !isApiErrorBody;
  }
  return false;
}

export class OfflineQueue {
  private operations: QueuedOperation[];
  private listeners = new Set<() => void>();
  private flushPromise: Promise<FlushResult> | null = null;

  private readonly storage: QueueStorage | null;
  private readonly sendBatch: SendBatch;
  private readonly ownerIdProvider: () => string | null;

  constructor(
    storage: QueueStorage | null = browserStorage(),
    sendBatch: SendBatch = syncApi.batch,
    ownerIdProvider: () => string | null = currentRiderId,
  ) {
    this.storage = storage;
    this.sendBatch = sendBatch;
    this.ownerIdProvider = ownerIdProvider;
    this.operations = this.load();
  }

  private load(): QueuedOperation[] {
    try {
      const raw = this.storage?.getItem(STORAGE_KEY);
      if (!raw) return [];
      const parsed = JSON.parse(raw) as unknown;
      if (!Array.isArray(parsed)) return [];
      return parsed.filter(
        (op): op is QueuedOperation =>
          op !== null &&
          typeof op === "object" &&
          typeof (op as QueuedOperation).clientOperationId === "string" &&
          typeof (op as QueuedOperation).type === "string" &&
          typeof (op as QueuedOperation).payload === "object",
      );
    } catch {
      return [];
    }
  }

  private persistAndNotify(): void {
    try {
      if (this.operations.length === 0) this.storage?.removeItem(STORAGE_KEY);
      else this.storage?.setItem(STORAGE_KEY, JSON.stringify(this.operations));
    } catch {
      // Quota/blocked storage: keep the in-memory queue so this session can
      // still flush; it just won't survive a reload.
    }
    this.listeners.forEach((listener) => listener());
  }

  /** Stable snapshot reference for useSyncExternalStore. */
  getSnapshot = (): QueuedOperation[] => this.operations;

  subscribe = (listener: () => void): (() => void) => {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  };

  pendingFor(ownerId: string | null): QueuedOperation[] {
    return this.operations.filter((op) => op.ownerId === ownerId);
  }

  enqueue(type: SyncOperationType, body: Record<string, unknown>): QueuedOperation {
    const clientUuid = typeof body.clientUuid === "string" ? body.clientUuid : newClientUuid();
    const existing = this.operations.find(
      (op) => op.type === type && op.payload.clientUuid === clientUuid,
    );
    if (existing) return existing;

    const operation: QueuedOperation = {
      clientOperationId: clientUuid,
      type,
      payload: { ...body, clientUuid },
      ownerId: this.ownerIdProvider(),
      queuedAt: new Date().toISOString(),
      attempts: 0,
      lastError: null,
    };
    this.operations = [...this.operations, operation];
    this.persistAndNotify();
    return operation;
  }

  /**
   * Run a create now; if it fails on the network, queue it for sync instead
   * of losing the entry. Non-network errors propagate untouched.
   */
  async createOrQueue<TBody extends { clientUuid: string }, TData>(
    type: SyncOperationType,
    body: TBody,
    create: (body: TBody) => Promise<TData>,
  ): Promise<CreateResult<TData>> {
    try {
      const data = await create(body);
      return { queued: false, data };
    } catch (error) {
      if (!isNetworkError(error)) throw error;
      this.enqueue(type, { ...body });
      return { queued: true, data: null };
    }
  }

  /** Drop operations the server has already rejected, at the rider's request. */
  discardFailed(ownerId: string | null): void {
    const next = this.operations.filter((op) => !(op.ownerId === ownerId && op.lastError));
    if (next.length !== this.operations.length) {
      this.operations = next;
      this.persistAndNotify();
    }
  }

  /**
   * Replay the current rider's queued operations through /sync/batch.
   * Concurrent calls share one in-flight flush. Only APPLIED operations are
   * removed; FAILED ones stay with their server error recorded, and a batch
   * that never got an answer (still offline, auth expired) changes nothing.
   */
  flush(): Promise<FlushResult> {
    this.flushPromise ??= this.doFlush().finally(() => {
      this.flushPromise = null;
    });
    return this.flushPromise;
  }

  private async doFlush(): Promise<FlushResult> {
    const ownerId = this.ownerIdProvider();
    let applied = 0;
    let failed = 0;
    if (!ownerId) return { applied, failed, remaining: this.operations.length };

    const attempted = new Set<string>();
    for (;;) {
      const batch = this.pendingFor(ownerId)
        .filter((op) => !attempted.has(op.clientOperationId))
        .slice(0, MAX_BATCH_SIZE);
      if (batch.length === 0) break;

      let response: SyncBatchResponse;
      try {
        response = await this.sendBatch({
          operations: batch.map((op) => ({
            clientOperationId: op.clientOperationId,
            type: op.type,
            payload: op.payload,
          })),
        });
      } catch {
        break; // still unreachable / unauthenticated - keep everything queued
      }

      batch.forEach((op) => attempted.add(op.clientOperationId));
      const resultsById = new Map(response.results.map((r) => [r.clientOperationId, r]));
      let progressed = false;
      this.operations = this.operations.flatMap((op) => {
        const result = resultsById.get(op.clientOperationId);
        if (!result || op.ownerId !== ownerId) return [op];
        progressed = true;
        if (result.status === "APPLIED") {
          applied += 1;
          return [];
        }
        failed += 1;
        return [
          {
            ...op,
            attempts: op.attempts + 1,
            lastError: result.errorMessage ?? result.errorCode ?? "Sync failed",
          },
        ];
      });
      this.persistAndNotify();

      // Only continue while operations are actually draining; failed ones
      // are excluded from later batches in this flush via `attempted`.
      if (!progressed || batch.length < MAX_BATCH_SIZE) break;
    }

    return { applied, failed, remaining: this.pendingFor(ownerId).length };
  }
}

export const offlineQueue = new OfflineQueue();
