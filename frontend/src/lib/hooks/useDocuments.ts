import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { documentsApi, type UploadDocumentInput } from "@/lib/api/documents";

export function useDocuments() {
  return useQuery({ queryKey: ["documents"], queryFn: documentsApi.list });
}

export function useUploadDocument() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: UploadDocumentInput) => documentsApi.upload(input),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["documents"] }),
  });
}

export function useDeleteDocument() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (documentId: string) => documentsApi.remove(documentId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["documents"] }),
  });
}
