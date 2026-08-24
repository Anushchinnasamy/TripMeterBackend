import { http } from "./client";
import type { SyncBatchRequest, SyncBatchResponse } from "./types";

export const syncApi = {
  batch: (body: SyncBatchRequest) => http.post<SyncBatchResponse>("/sync/batch", body).then((r) => r.data),
};
