export type Role = 'PRACTICE' | 'REVIEWER' | 'ADMIN';
export type ClaimStatus = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'REJECTED';

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  username: string;
  role: Role;
}

export interface User {
  username: string;
  role: Role;
}

/** RFC 9457 problem details, as returned by every service. */
export interface Problem {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  violations?: RuleViolation[];
}

export interface RuleViolation {
  rule: string;
  itemId: string | null;
  message: string;
}

export interface ClaimItem {
  id: string;
  serviceCode: string;
  quantity: number;
  treatmentDate: string;
  frozenPriceCents: number | null;
}

export interface StatusChange {
  from: ClaimStatus | null;
  to: ClaimStatus;
  changedBy: string;
  changedAt: string;
  reason: string | null;
}

export interface Claim {
  id: string;
  practiceId: string;
  patientPseudonym: string;
  quarter: string;
  status: ClaimStatus;
  totalAmountCents: number;
  version: number;
  createdAt: string;
  items: ClaimItem[];
  history: StatusChange[];
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CatalogItem {
  code: string;
  description: string;
  priceCents: number;
  validFrom: string;
  validTo: string | null;
  maxPerQuarter: number;
  version: number;
}
