import { AxiosError } from "axios";
import { describe, expect, it, vi } from "vitest";
import { ApiRequestError } from "../api/client";
import type { SyncBatchResponse } from "../api/types";
import { isNetworkError, OfflineQueue, type QueueStorage } from "./offlineQueue";

function fakeStorage(): QueueStorage & { data: Map<string, string> } {
  const data = new Map<string, string>();
  return {
    data,
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => void data.set(key, value),
    removeItem: (key) => void data.delete(key),
  };
}

const shiftBody = { clientUuid: "11111111-1111-4111-8111-111111111111", grossEarnings: 1800 };

function appliedResponse(ids: string[]): SyncBatchResponse {
  return {
    results: ids.map((clientOperationId) => ({
      clientOperationId,
      status: "APPLIED" as const,
      resultId: "22222222-2222-4222-8222-222222222222",
      errorCode: null,
      errorMessage: null,
    })),
  };
}

describe("isNetworkError", () => {
  it("queues only failures with no business answer from the backend", () => {
    expect(isNetworkError(new AxiosError("Network Error"))).toBe(true);
    expect(
      isNetworkError(
        new ApiRequestError({ code: "VALIDATION_ERROR", message: "bad", fieldErrors: [], timestamp: "2026-12-28T00:00:00Z", path: "/api/v1/shifts" }, 400),
      ),
    ).toBe(false);
    expect(
      isNetworkError(new ApiRequestError({ code: "UNAUTHORIZED", message: "no", fieldErrors: [], timestamp: "2026-12-28T00:00:00Z", path: "/api/v1/shifts" }, 401)),
    ).toBe(false);

    const gateway = new AxiosError("Bad Gateway");
    gateway.response = {
      status: 502,
      data: "<html>bad gateway</html>",
      statusText: "Bad Gateway",
      headers: {},
      config: {} as never,
    };
    expect(isNetworkError(gateway)).toBe(true);

    const backend500 = new AxiosError("Server Error");
    backend500.response = {
      status: 503,
      data: { code: "INTERNAL_ERROR", message: "boom" },
      statusText: "Service Unavailable",
      headers: {},
      config: {} as never,
    };
    expect(isNetworkError(backend500)).toBe(false);
    expect(isNetworkError(new Error("random"))).toBe(false);
  });
});

describe("OfflineQueue", () => {
  it("persists queued operations across instances and dedupes by clientUuid", () => {
    const storage = fakeStorage();
    const queue = new OfflineQueue(storage, vi.fn(), () => "rider-1");
    queue.enqueue("SHIFT_CREATE", { ...shiftBody });
    queue.enqueue("SHIFT_CREATE", { ...shiftBody });

    const reloaded = new OfflineQueue(storage, vi.fn(), () => "rider-1");
    expect(reloaded.getSnapshot()).toHaveLength(1);
    expect(reloaded.getSnapshot()[0].payload.clientUuid).toBe(shiftBody.clientUuid);
    expect(reloaded.getSnapshot()[0].ownerId).toBe("rider-1");
  });

  it("queues a create on network failure but rethrows business errors", async () => {
    const queue = new OfflineQueue(fakeStorage(), vi.fn(), () => "rider-1");

    const queued = await queue.createOrQueue("SHIFT_CREATE", shiftBody, async () => {
      throw new AxiosError("Network Error");
    });
    expect(queued).toEqual({ queued: true, data: null });
    expect(queue.getSnapshot()).toHaveLength(1);

    await expect(
      queue.createOrQueue("EXPENSE_CREATE", { clientUuid: "33333333-3333-4333-8333-333333333333" }, async () => {
        throw new ApiRequestError({ code: "VALIDATION_ERROR", message: "bad", fieldErrors: [], timestamp: "2026-12-28T00:00:00Z", path: "/api/v1/shifts" }, 400);
      }),
    ).rejects.toBeInstanceOf(ApiRequestError);
    expect(queue.getSnapshot()).toHaveLength(1);
  });

  it("flush removes only APPLIED operations and keeps FAILED with its error", async () => {
    const sendBatch = vi.fn(async (): Promise<SyncBatchResponse> => ({
      results: [
        {
          clientOperationId: shiftBody.clientUuid,
          status: "APPLIED",
          resultId: "22222222-2222-4222-8222-222222222222",
          errorCode: null,
          errorMessage: null,
        },
        {
          clientOperationId: "44444444-4444-4444-8444-444444444444",
          status: "FAILED",
          resultId: null,
          errorCode: "VALIDATION_ERROR",
          errorMessage: "endOdometer must be >= startOdometer",
        },
      ],
    }));
    const queue = new OfflineQueue(fakeStorage(), sendBatch, () => "rider-1");
    queue.enqueue("SHIFT_CREATE", { ...shiftBody });
    queue.enqueue("EXPENSE_CREATE", { clientUuid: "44444444-4444-4444-8444-444444444444", amount: 100 });

    const result = await queue.flush();

    expect(result).toEqual({ applied: 1, failed: 1, remaining: 1 });
    expect(queue.getSnapshot()[0].lastError).toContain("endOdometer");
    expect(queue.getSnapshot()[0].attempts).toBe(1);

    queue.discardFailed("rider-1");
    expect(queue.getSnapshot()).toHaveLength(0);
  });

  it("keeps everything queued when the batch never gets an answer", async () => {
    const queue = new OfflineQueue(
      fakeStorage(),
      vi.fn(async () => {
        throw new AxiosError("Network Error");
      }),
      () => "rider-1",
    );
    queue.enqueue("SHIFT_CREATE", { ...shiftBody });

    const result = await queue.flush();
    expect(result).toEqual({ applied: 0, failed: 0, remaining: 1 });
    expect(queue.getSnapshot()[0].lastError).toBeNull();
  });

  it("shares one in-flight flush across concurrent triggers", async () => {
    let release!: (value: SyncBatchResponse) => void;
    const sendBatch = vi.fn(
      () => new Promise<SyncBatchResponse>((resolve) => (release = resolve)),
    );
    const queue = new OfflineQueue(fakeStorage(), sendBatch, () => "rider-1");
    queue.enqueue("SHIFT_CREATE", { ...shiftBody });

    const first = queue.flush();
    const second = queue.flush();
    release(appliedResponse([shiftBody.clientUuid]));

    await expect(first).resolves.toEqual({ applied: 1, failed: 0, remaining: 0 });
    await expect(second).resolves.toEqual({ applied: 1, failed: 0, remaining: 0 });
    expect(sendBatch).toHaveBeenCalledTimes(1);
  });

  it("never flushes another rider's queued operations", async () => {
    const sendBatch = vi.fn(async (body: { operations: { clientOperationId: string }[] }) =>
      appliedResponse(body.operations.map((op) => op.clientOperationId)),
    );
    const storage = fakeStorage();
    new OfflineQueue(storage, sendBatch, () => "rider-1").enqueue("SHIFT_CREATE", { ...shiftBody });

    const otherRider = new OfflineQueue(storage, sendBatch, () => "rider-2");
    const result = await otherRider.flush();

    expect(result.applied).toBe(0);
    expect(sendBatch).not.toHaveBeenCalled();
    expect(otherRider.getSnapshot()).toHaveLength(1);
  });

  it("chunks flushes at the backend batch cap without re-sending failures", async () => {
    const batchSizes: number[] = [];
    const sendBatch = vi.fn(async (body: { operations: { clientOperationId: string }[] }) => {
      batchSizes.push(body.operations.length);
      // First (full) batch all fails; the remainder applies.
      if (batchSizes.length === 1) {
        return {
          results: body.operations.map((op) => ({
            clientOperationId: op.clientOperationId,
            status: "FAILED" as const,
            resultId: null,
            errorCode: "VALIDATION_ERROR",
            errorMessage: "bad entry",
          })),
        };
      }
      return appliedResponse(body.operations.map((op) => op.clientOperationId));
    });
    const queue = new OfflineQueue(fakeStorage(), sendBatch, () => "rider-1");
    for (let i = 0; i < 201; i += 1) {
      queue.enqueue("EXPENSE_CREATE", {
        clientUuid: `00000000-0000-4000-8000-${String(i).padStart(12, "0")}`,
        amount: i,
      });
    }

    const result = await queue.flush();

    expect(batchSizes).toEqual([200, 1]);
    expect(result).toEqual({ applied: 1, failed: 200, remaining: 200 });
  });
});
