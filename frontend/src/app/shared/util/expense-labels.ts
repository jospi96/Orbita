import { ExpenseItemResponse, ExpenseReportResponse } from '@core/api/generated/models';
import { formatDate } from './format';

export type ExpenseKind = ExpenseItemResponse['kind'];
export type TripArea = ExpenseReportResponse['area'];
type ExpenseStatus = ExpenseReportResponse['status'];

export const EXPENSE_STATUS: Record<ExpenseStatus, { label: string; badge: string }> = {
  DRAFT: { label: 'Da mandare', badge: 'badge' },
  SUBMITTED: { label: 'In attesa', badge: 'badge badge--warning' },
  APPROVED: { label: 'Approvata, da rimborsare', badge: 'badge badge--success' },
  REJECTED: { label: 'Da correggere', badge: 'badge badge--danger' },
  REIMBURSED: { label: 'Rimborsata', badge: 'badge' },
};

export const EXPENSE_KINDS: readonly { code: ExpenseKind; label: string }[] = [
  { code: 'TRANSPORT', label: 'Treno, aereo, mezzi pubblici' },
  { code: 'TAXI', label: 'Taxi o noleggio con conducente' },
  { code: 'CAR', label: 'Auto propria' },
  { code: 'PARKING', label: 'Parcheggio e pedaggi' },
  { code: 'LODGING', label: 'Alloggio' },
  { code: 'MEALS', label: 'Pasti' },
  { code: 'OTHER', label: 'Altro' },
];

export const TRIP_AREAS: readonly { code: TripArea; label: string }[] = [
  { code: 'NONE', label: 'Nessuna trasferta, solo spese' },
  { code: 'SAME_TOWN', label: 'Trasferta nel comune della sede' },
  { code: 'ITALY', label: 'Trasferta in Italia' },
  { code: 'ABROAD', label: 'Trasferta all’estero' },
];

export function expenseKind(kind: ExpenseKind): string {
  return EXPENSE_KINDS.find((k) => k.code === kind)?.label ?? kind;
}

/** Pasti, alloggio e taxi in Italia restano esenti solo se pagati con carta o bonifico. */
export function needsTraceablePayment(kind: ExpenseKind, area: TripArea): boolean {
  return area !== 'ABROAD' && (kind === 'MEALS' || kind === 'LODGING' || kind === 'TAXI');
}

export function expensePeriod(report: ExpenseReportResponse): string {
  return report.startsOn === report.endsOn
    ? formatDate(report.startsOn)
    : `${formatDate(report.startsOn)} - ${formatDate(report.endsOn)}`;
}
