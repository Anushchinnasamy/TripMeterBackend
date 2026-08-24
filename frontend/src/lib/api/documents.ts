import { http } from "./client";
import type { DocType, DocumentResponse, DocumentUrlResponse } from "./types";

export interface UploadDocumentInput {
  file: File;
  docType: DocType;
  title: string;
  vehicleId?: string;
  issueDate?: string;
  expiryDate?: string;
}

export const documentsApi = {
  list: () => http.get<DocumentResponse[]>("/documents").then((r) => r.data),
  upload: (input: UploadDocumentInput) => {
    const form = new FormData();
    form.append("file", input.file);
    form.append("docType", input.docType);
    form.append("title", input.title);
    if (input.vehicleId) form.append("vehicleId", input.vehicleId);
    if (input.issueDate) form.append("issueDate", input.issueDate);
    if (input.expiryDate) form.append("expiryDate", input.expiryDate);
    return http
      .post<DocumentResponse>("/documents", form, { headers: { "Content-Type": "multipart/form-data" } })
      .then((r) => r.data);
  },
  getUrl: (documentId: string) => http.get<DocumentUrlResponse>(`/documents/${documentId}/url`).then((r) => r.data),
  remove: (documentId: string) => http.delete<void>(`/documents/${documentId}`).then((r) => r.data),
};
