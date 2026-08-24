// Types mirror the backend DTOs verbatim (see backend audit). Do not add fields
// that the backend does not return, and do not recompute values it already owns.

// ---------- Shared ----------
export type UUID = string;
export type ISODate = string; // yyyy-MM-dd (LocalDate)
export type ISODateTime = string; // Instant, ISO-8601
export type YearMonth = string; // yyyy-MM

export interface ApiFieldError {
  field: string;
  message: string;
}

export interface ApiError {
  code: ErrorCode | string;
  message: string;
  timestamp: ISODateTime;
  path: string;
  fieldErrors?: ApiFieldError[];
}

export type ErrorCode =
  | "VALIDATION_ERROR"
  | "ODOMETER_REGRESSION"
  | "ODOMETER_OVERLAP"
  | "INSUFFICIENT_DATA"
  | "NO_BASELINE"
  | "NEGATIVE_BASELINE"
  | "INSUFFICIENT_COHORT"
  | "NOT_CONFIGURED"
  | "NOT_FOUND"
  | "ALREADY_EXISTS"
  | "UNAUTHORIZED"
  | "FORBIDDEN"
  | "STEP_UP_REQUIRED"
  | "RATE_LIMITED"
  | "UNSUPPORTED_FILE_TYPE"
  | "FILE_TOO_LARGE"
  | "BATCH_TOO_LARGE"
  | "INVALID_VEHICLE_TYPE_FIELDS"
  | "LIMIT_EXCEEDED"
  | "OTP_INVALID"
  | "OTP_EXPIRED"
  | "CONFLICT"
  | "INTERNAL_ERROR";

export interface SpringPage<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
  numberOfElements: number;
  empty: boolean;
}

// ---------- Enums ----------
export type DocType =
  | "DRIVING_LICENCE"
  | "RC"
  | "INSURANCE"
  | "PUC"
  | "FITNESS"
  | "PERMIT"
  | "AADHAAR_MASKED"
  | "PAN"
  | "BANK_PROOF"
  | "OTHER";

export type DocumentExpiryStatus = "VALID" | "EXPIRING_SOON" | "EXPIRED";

export type ExpenseCategory =
  | "MAINTENANCE"
  | "TYRE"
  | "SERVICE"
  | "INSURANCE"
  | "EMI"
  | "PHONE_DATA"
  | "FINE"
  | "PARKING"
  | "GEAR"
  | "OTHER";

export type RecurringPeriod = "MONTHLY" | "WEEKLY";
export type ChargeSource = "HOME" | "PUBLIC" | "SWAP";
export type EmiStatus = "DUE" | "PAID" | "LATE" | "PREPAID";
export type MonthlyEntrySource = "MANUAL" | "DERIVED";
export type VehicleType = "PETROL" | "EV";
export type ServiceDueStatus = "OK" | "WARNING" | "ALERT";
export type RevealableField = "RECOVERY_PHONE" | "LICENCE_NUMBER";
export type SyncOperationType =
  | "SHIFT_CREATE"
  | "FUEL_ENTRY_CREATE"
  | "CHARGE_ENTRY_CREATE"
  | "EXPENSE_CREATE";
export type SyncOperationStatus = "APPLIED" | "FAILED";

// ---------- Auth ----------
export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RefreshRequest {
  refreshToken: string;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  expiresInSeconds: number;
}

export interface VerifyPasswordRequest {
  password: string;
}

export interface StepUpResponse {
  verified: boolean;
  validForSeconds: number;
}

// ---------- Benchmarks ----------
export interface CityBenchmarkResponse {
  city: string;
  platformId: UUID;
  periodStart: ISODate;
  periodEnd: ISODate;
  granularity: "WEEKLY";
  p25NetPerHour: number | null;
  p50NetPerHour: number | null;
  p75NetPerHour: number | null;
  riderCount: number;
  reason: "INSUFFICIENT_COHORT" | "NOT_CONFIGURED" | null;
}

// ---------- Documents ----------
export interface DocumentResponse {
  id: UUID;
  vehicleId: UUID | null;
  docType: DocType;
  title: string;
  fileSize: number;
  mimeType: string;
  issueDate: ISODate | null;
  expiryDate: ISODate | null;
  expiryStatus: DocumentExpiryStatus;
  daysRemaining: number | null;
  uploadedAt: ISODateTime;
}

export interface DocumentUrlResponse {
  url: string;
  expiresAt: ISODateTime;
}

// ---------- Earnings ----------
export interface DailySummaryResponse {
  vehicleId: UUID;
  summaryDate: ISODate;
  gross: number;
  tips: number;
  variableCost: number;
  fixedCostAllocated: number;
  net: number;
  distanceKm: number;
  hours: number;
  ordersCount: number;
  // Null whenever the denominator (hours/distance) is zero — the backend
  // uses a safe-divide that returns null rather than dividing by zero, and
  // Jackson's non_null inclusion setting omits null fields from the JSON
  // entirely, so a missing key deserializes to `undefined` here.
  netPerHour: number | null;
  costPerKm: number | null;
}

export interface EarningsRollupResponse {
  from: ISODate;
  to: ISODate;
  gross: number;
  tips: number;
  variableCost: number;
  fixedCostAllocated: number;
  net: number;
  distanceKm: number;
  hours: number;
  ordersCount: number;
  // See DailySummaryResponse — null when hours/distance is zero.
  netPerHour: number | null;
  costPerKm: number | null;
  daysWorked: number;
}

export interface EarningsDashboardResponse {
  today: DailySummaryResponse[];
  weekToDate: EarningsRollupResponse;
  monthToDate: EarningsRollupResponse;
}

// ---------- EV projection ----------
export interface EvProjectionRequest {
  evPrice: number;
  evEfficiencyKmPerKwh: number;
  electricityTariffPerUnit: number;
  evMaintenanceRatePerKm: number;
}

export interface EvProjectionResponse {
  currentVehicleId: UUID;
  // Null when the vehicle has no fuel-cost-per-km yet (insufficient mileage
  // data) or, for savingsPerKm, whenever currentCostPerKm itself is null.
  currentCostPerKm: number | null;
  projectedEvCostPerKm: number;
  savingsPerKm: number | null;
  evPrice: number;
  monthlyDistanceKm: number;
  breakevenKm: number | null;
  breakevenMonths: number | null;
  reason: "INSUFFICIENT_DATA" | "NEGATIVE_SAVINGS" | null;
}

// ---------- Expenses ----------
export interface CreateExpenseRequest {
  vehicleId?: UUID | null;
  category: ExpenseCategory;
  amount: number;
  incurredAt: ISODateTime;
  description?: string | null;
  odometer?: number | null;
  clientUuid: UUID;
}

export interface ExpenseResponse {
  id: UUID;
  vehicleId: UUID | null;
  category: ExpenseCategory;
  amount: number;
  incurredAt: ISODateTime;
  description: string | null;
  odometer: number | null;
  clientUuid: UUID;
}

export interface FixedCostAllocationResponse {
  yearMonth: YearMonth;
  totalFixedCosts: number;
  workingDays: number;
  perDayAllocation: number;
}

export interface CreateRecurringExpenseRequest {
  vehicleId?: UUID | null;
  category: ExpenseCategory;
  amount: number;
  period: RecurringPeriod;
  startDate: ISODate;
  endDate?: ISODate | null;
}

export interface RecurringExpenseResponse {
  id: UUID;
  vehicleId: UUID | null;
  category: ExpenseCategory;
  amount: number;
  period: RecurringPeriod;
  startDate: ISODate;
  endDate: ISODate | null;
  active: boolean;
}

export interface MaintenanceRateResponse {
  vehicleId: UUID;
  ratePerKm: number;
  estimated: boolean;
  totalDistanceKm: number;
  totalMaintenanceCost: number;
}

// ---------- Export ----------
export interface DataExportResponse {
  riderId: UUID;
  generatedAt: ISODateTime;
  sections: Record<string, unknown>;
}

// ---------- Fuel / Charge / Mileage ----------
export interface CreateChargeEntryRequest {
  vehicleId: UUID;
  chargedAt: ISODateTime;
  odometer: number;
  unitsKwh: number;
  tariffPerUnit: number;
  socBeforePct: number;
  socAfterPct: number;
  source: ChargeSource;
  clientUuid: UUID;
}

export interface ChargeEntryResponse {
  id: UUID;
  vehicleId: UUID;
  chargedAt: ISODateTime;
  odometer: number;
  unitsKwh: number;
  tariffPerUnit: number;
  socBeforePct: number;
  socAfterPct: number;
  source: ChargeSource;
  clientUuid: UUID;
}

export interface CreateFuelEntryRequest {
  vehicleId: UUID;
  filledAt: ISODateTime;
  odometer: number;
  litres: number;
  pricePerLitre: number;
  totalAmount: number;
  isTankFull: boolean;
  stationName?: string | null;
  clientUuid: UUID;
}

export interface FuelEntryResponse {
  id: UUID;
  vehicleId: UUID;
  filledAt: ISODateTime;
  odometer: number;
  litres: number;
  pricePerLitre: number;
  totalAmount: number;
  tankFull: boolean;
  stationName: string | null;
  clientUuid: UUID;
}

export interface FuelPriceResponse {
  state: string | null;
  pricePerLitre: number | null;
  effectiveDate: ISODate | null;
  source: string | null;
  reason: "NOT_CONFIGURED" | "INSUFFICIENT_DATA" | null;
}

export interface MileageIntervalResponse {
  fromAt: ISODateTime;
  toAt: ISODateTime;
  distanceKm: number;
  quantityConsumed: number;
  ratio: number;
}

export interface MileageResponse {
  vehicleId: UUID;
  vehicleType: VehicleType;
  unit: "KM_PER_LITRE" | "KM_PER_KWH";
  rollingValue: number | null;
  rollingValueReason: "INSUFFICIENT_DATA" | null;
  costPerKm: number | null;
  costPerKmReason: "INSUFFICIENT_DATA" | null;
  trend: string | null;
  intervals: MileageIntervalResponse[];
}

// ---------- Jobs (internal, not surfaced in rider UI) ----------
export interface JobRunSummary {
  documentRemindersSent: number;
  emiInstallmentsMarkedLate: number;
  outboxProcessed: number;
  outboxDeadLettered: number;
}

// ---------- Loans ----------
export interface CreateLoanRequest {
  vehicleId?: UUID | null;
  lenderName: string;
  accountNumber: string;
  principal: number;
  annualInterestRate: number;
  tenureMonths: number;
  firstEmiDate: ISODate;
  emiAmount?: number | null;
}

export interface LoanResponse {
  id: UUID;
  vehicleId: UUID | null;
  lenderName: string;
  accountNumberMasked: string;
  principal: number;
  annualInterestRate: number;
  tenureMonths: number;
  firstEmiDate: ISODate;
  emiAmount: number;
  active: boolean;
  closedAt: ISODateTime | null;
}

export interface LoanSummaryResponse {
  emiAmount: number;
  totalInterestPayable: number;
  interestPaidToDate: number;
  outstandingPrincipal: number;
  installmentsRemaining: number;
  nextDueDate: ISODate | null;
  percentRepaid: number;
}

export interface EmiPaymentResponse {
  id: UUID;
  installmentNo: number;
  dueDate: ISODate;
  emiAmount: number;
  principalComponent: number;
  interestComponent: number;
  outstandingAfter: number;
  status: EmiStatus;
  paidAt: ISODateTime | null;
  paidAmount: number | null;
}

export interface PrepaymentSimulationRequest {
  month: number;
  amount: number;
}

export interface PrepaymentSimulationResponse {
  originalTenureMonths: number;
  originalTotalInterest: number;
  revisedTenureMonths: number;
  revisedTotalInterest: number;
  interestSaved: number;
  monthsSaved: number;
}

// ---------- Monthly ledger ----------
export interface CreateManualMonthlyEntryRequest {
  yearMonth: YearMonth;
  grossEarnings: number;
  totalExpenses: number;
  netEarnings: number;
  workingDays: number;
  totalKm?: number | null;
  totalHours?: number | null;
  note?: string | null;
  clientUuid: UUID;
}

export interface MonthlyEntryResponse {
  id: UUID;
  yearMonth: YearMonth;
  source: MonthlyEntrySource;
  grossEarnings: number;
  totalExpenses: number;
  netEarnings: number;
  workingDays: number;
  totalKm: number | null;
  totalHours: number | null;
  note: string | null;
}

export interface GrowthResponse {
  yearMonth: YearMonth;
  currentNetEarnings: number;
  previousNetEarnings: number | null;
  growthPercent: number | null;
  reason: "INSUFFICIENT_DATA" | "NO_BASELINE" | "NEGATIVE_BASELINE" | null;
}

// ---------- Platforms ----------
export interface CreatePlatformRequest {
  code: string;
  displayName: string;
}

export interface PlatformResponse {
  id: UUID;
  code: string;
  displayName: string;
  system: boolean;
}

// ---------- Rider profile ----------
export interface RiderProfileResponse {
  riderId: UUID;
  email: string;
  displayName: string;
  fullName: string | null;
  recoveryPhoneMasked: string | null;
  recoveryPhoneVerified: boolean;
  dateOfBirth: ISODate | null;
  city: string | null;
  state: string | null;
  pincode: string | null;
  licenceNumberMasked: string | null;
  licenceExpiry: ISODate | null;
  bloodGroup: string | null;
  preferredLanguage: string | null;
  monthlyIncomeGoal: number | null;
  avatarKey: string | null;
  createdAt: ISODateTime;
  updatedAt: ISODateTime;
}

export interface UpdateProfileRequest {
  fullName?: string | null;
  recoveryPhone?: string | null;
  dateOfBirth?: ISODate | null;
  city?: string | null;
  state?: string | null;
  pincode?: string | null;
  licenceNumber?: string | null;
  licenceExpiry?: ISODate | null;
  bloodGroup?: string | null;
  preferredLanguage?: "en" | "ta" | "hi" | null;
  monthlyIncomeGoal?: number | null;
  avatarKey?: string | null;
}

export interface RevealRequest {
  field: RevealableField;
}

export interface RevealResponse {
  field: RevealableField;
  value: string;
}

export interface VerifyOtpRequest {
  otp: string;
}

export interface EmergencyContactRequest {
  name: string;
  relation: string;
  phone: string;
}

export interface EmergencyContactResponse {
  id: UUID;
  name: string;
  relation: string;
  phoneMasked: string;
  primary: boolean;
}

// ---------- Shifts ----------
export interface CreateShiftRequest {
  vehicleId: UUID;
  platformId: UUID;
  startedAt: ISODateTime;
  endedAt: ISODateTime;
  grossEarnings: number;
  tips?: number | null;
  ordersCount?: number | null;
  startOdometer: number;
  endOdometer: number;
  notes?: string | null;
  clientUuid: UUID;
}

export interface ShiftResponse {
  id: UUID;
  vehicleId: UUID;
  platformId: UUID;
  startedAt: ISODateTime;
  endedAt: ISODateTime;
  grossEarnings: number;
  tips: number | null;
  ordersCount: number;
  startOdometer: number;
  endOdometer: number;
  notes: string | null;
  clientUuid: UUID;
  supersededBy: UUID | null;
}

export interface ShiftPageResponse {
  items: ShiftResponse[];
  nextCursor: string | null;
}

// ---------- Sync ----------
export interface SyncOperationRequest {
  clientOperationId: UUID;
  type: SyncOperationType;
  payload: Record<string, unknown>;
}

export interface SyncBatchRequest {
  operations: SyncOperationRequest[];
}

export interface SyncOperationResult {
  clientOperationId: UUID;
  status: SyncOperationStatus;
  resultId: UUID | null;
  errorCode: string | null;
  errorMessage: string | null;
}

export interface SyncBatchResponse {
  results: SyncOperationResult[];
}

// ---------- Vehicles ----------
export interface ServiceDueResponse {
  kmSinceService: number | null;
  kmToService: number | null;
  status: ServiceDueStatus;
}

export interface CreateVehicleRequest {
  nickname: string;
  make: string;
  model: string;
  type: VehicleType;
  registrationNo: string;
  purchasePrice?: number | null;
  purchaseDate?: ISODate | null;
  tankCapacityL?: number | null;
  batteryKwh?: number | null;
  currentOdometer?: number | null;
  serviceIntervalKm?: number | null;
}

export interface UpdateVehicleRequest {
  nickname: string;
  make: string;
  model: string;
  registrationNo: string;
  purchasePrice?: number | null;
  purchaseDate?: ISODate | null;
  tankCapacityL?: number | null;
  batteryKwh?: number | null;
  currentOdometer?: number | null;
  serviceIntervalKm?: number | null;
  lastServiceOdometer?: number | null;
  lastServiceDate?: ISODate | null;
}

export interface VehicleResponse {
  id: UUID;
  nickname: string;
  make: string;
  model: string;
  type: VehicleType;
  registrationNoMasked: string;
  purchasePrice: number | null;
  purchaseDate: ISODate | null;
  tankCapacityL: number | null;
  batteryKwh: number | null;
  currentOdometer: number | null;
  serviceIntervalKm: number | null;
  lastServiceOdometer: number | null;
  lastServiceDate: ISODate | null;
  active: boolean;
  archived: boolean;
  // Null until the vehicle has both a service interval and a last-service
  // odometer baseline set — a freshly created vehicle has neither.
  serviceDue: ServiceDueResponse | null;
}
