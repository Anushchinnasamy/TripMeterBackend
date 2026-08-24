import { http } from "./client";
import type { CreatePlatformRequest, PlatformResponse } from "./types";

export const platformsApi = {
  list: () => http.get<PlatformResponse[]>("/platforms").then((r) => r.data),
  create: (body: CreatePlatformRequest) => http.post<PlatformResponse>("/platforms", body).then((r) => r.data),
};
