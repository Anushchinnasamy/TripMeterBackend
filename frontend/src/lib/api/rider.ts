import { http } from "./client";
import type {
  EmergencyContactRequest,
  EmergencyContactResponse,
  RevealRequest,
  RevealResponse,
  RiderProfileResponse,
  UpdateProfileRequest,
  VerifyOtpRequest,
} from "./types";

export const riderApi = {
  getProfile: () => http.get<RiderProfileResponse>("/me").then((r) => r.data),
  updateProfile: (body: UpdateProfileRequest) => http.put<RiderProfileResponse>("/me", body).then((r) => r.data),
  deleteAccount: () => http.delete<void>("/me").then((r) => r.data),
  reveal: (body: RevealRequest) => http.post<RevealResponse>("/me/reveal", body).then((r) => r.data),
  requestPhoneOtp: () => http.post<void>("/me/phone/request-otp").then((r) => r.data),
  verifyPhoneOtp: (body: VerifyOtpRequest) => http.post<void>("/me/phone/verify", body).then((r) => r.data),

  listEmergencyContacts: () =>
    http.get<EmergencyContactResponse[]>("/me/emergency-contacts").then((r) => r.data),
  createEmergencyContact: (body: EmergencyContactRequest) =>
    http.post<EmergencyContactResponse>("/me/emergency-contacts", body).then((r) => r.data),
  updateEmergencyContact: (contactId: string, body: EmergencyContactRequest) =>
    http.put<EmergencyContactResponse>(`/me/emergency-contacts/${contactId}`, body).then((r) => r.data),
  makeContactPrimary: (contactId: string) =>
    http.post<EmergencyContactResponse>(`/me/emergency-contacts/${contactId}/make-primary`).then((r) => r.data),
  deleteEmergencyContact: (contactId: string) =>
    http.delete<void>(`/me/emergency-contacts/${contactId}`).then((r) => r.data),
};
