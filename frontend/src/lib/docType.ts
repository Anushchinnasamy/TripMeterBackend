import type { DocType } from "@/lib/api/types";

export const DOC_TYPE_LABEL: Record<DocType, string> = {
  DRIVING_LICENCE: "Driving licence",
  RC: "Registration certificate",
  INSURANCE: "Insurance",
  PUC: "Pollution certificate",
  FITNESS: "Fitness certificate",
  PERMIT: "Permit",
  AADHAAR_MASKED: "Aadhaar",
  PAN: "PAN",
  BANK_PROOF: "Bank proof",
  OTHER: "Other",
};

export const DOC_TYPES: DocType[] = [
  "DRIVING_LICENCE",
  "RC",
  "INSURANCE",
  "PUC",
  "FITNESS",
  "PERMIT",
  "AADHAAR_MASKED",
  "PAN",
  "BANK_PROOF",
  "OTHER",
];
