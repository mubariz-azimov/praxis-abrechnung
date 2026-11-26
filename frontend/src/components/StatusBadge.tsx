import type { ClaimStatus } from '../api/types';
import { statusLabel } from '../format';

export function StatusBadge({ status }: { status: ClaimStatus }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{statusLabel[status]}</span>;
}
