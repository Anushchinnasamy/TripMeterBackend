import { http } from "./client";
import type { DataExportResponse } from "./types";

export const exportApi = {
  export: () => http.get<DataExportResponse>("/me/export").then((r) => r.data),
};
