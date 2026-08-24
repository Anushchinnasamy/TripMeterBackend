import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { riderApi } from "@/lib/api/rider";
import { authApi } from "@/lib/api/auth";
import type { EmergencyContactRequest, RevealableField, UpdateProfileRequest } from "@/lib/api/types";

export function useProfile() {
  return useQuery({ queryKey: ["profile"], queryFn: riderApi.getProfile });
}

export function useUpdateProfile() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: UpdateProfileRequest) => riderApi.updateProfile(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["profile"] }),
  });
}

export function useVerifyPassword() {
  return useMutation({ mutationFn: (password: string) => authApi.verifyPassword({ password }) });
}

export function useRevealField() {
  return useMutation({ mutationFn: (field: RevealableField) => riderApi.reveal({ field }) });
}

export function useDeleteAccount() {
  return useMutation({ mutationFn: () => riderApi.deleteAccount() });
}

export function useEmergencyContacts() {
  return useQuery({ queryKey: ["emergency-contacts"], queryFn: riderApi.listEmergencyContacts });
}

export function useCreateEmergencyContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: EmergencyContactRequest) => riderApi.createEmergencyContact(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["emergency-contacts"] }),
  });
}

export function useUpdateEmergencyContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ contactId, body }: { contactId: string; body: EmergencyContactRequest }) =>
      riderApi.updateEmergencyContact(contactId, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["emergency-contacts"] }),
  });
}

export function useMakeContactPrimary() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (contactId: string) => riderApi.makeContactPrimary(contactId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["emergency-contacts"] }),
  });
}

export function useDeleteEmergencyContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (contactId: string) => riderApi.deleteEmergencyContact(contactId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["emergency-contacts"] }),
  });
}
