import { AbsenceResponse, LeaveBalance, TimesheetResponse } from '@core/api/generated/models';
import { formatDate } from '@shared/util/format';

export type LeaveType = AbsenceResponse['type'];
type LeaveStatus = AbsenceResponse['status'];
type HoursStatus = TimesheetResponse['status'];

export const LEAVE_TYPES: readonly { code: LeaveType; label: string }[] = [
  { code: 'VACATION', label: 'Ferie' },
  { code: 'PERMIT', label: 'Permesso' },
  { code: 'SICKNESS', label: 'Malattia' },
  { code: 'MATERNITY', label: 'Maternità o paternità' },
  { code: 'UNPAID', label: 'Permesso non retribuito' },
  { code: 'OTHER', label: 'Altro' },
];

export function leaveLabel(type: LeaveType): string {
  return LEAVE_TYPES.find((t) => t.code === type)?.label ?? type;
}

export const LEAVE_STATUS: Record<LeaveStatus, { label: string; badge: string }> = {
  PENDING: { label: 'In attesa', badge: 'badge badge--warning' },
  APPROVED: { label: 'Approvata', badge: 'badge badge--success' },
  REJECTED: { label: 'Rifiutata', badge: 'badge badge--danger' },
  CANCELLED: { label: 'Annullata', badge: 'badge' },
};

export const HOURS_STATUS: Record<HoursStatus, { label: string; badge: string }> = {
  DRAFT: { label: 'Da mandare', badge: 'badge' },
  SUBMITTED: { label: 'In attesa', badge: 'badge badge--warning' },
  APPROVED: { label: 'Approvate', badge: 'badge badge--success' },
  REJECTED: { label: 'Da correggere', badge: 'badge badge--danger' },
};

export function formatHours(hours: number): string {
  return new Intl.NumberFormat('it', { maximumFractionDigits: 2 }).format(hours);
}

export function hoursLabel(hours: number): string {
  return `${formatHours(hours)} ${hours === 1 ? 'ora' : 'ore'}`;
}

export function leavePeriod(absence: AbsenceResponse): string {
  return absence.startsOn === absence.endsOn
    ? formatDate(absence.startsOn)
    : `${formatDate(absence.startsOn)} - ${formatDate(absence.endsOn)}`;
}

/** Ore di ferie o permessi: a fine anno sono già tolte quelle in attesa. */
export function balanceLabel(balance: LeaveBalance): string {
  return `Disponibili ${hoursLabel(balance.available)}, a fine anno ${formatHours(balance.yearEnd)}`;
}

/** "marzo 2027" da un giorno del mese. */
export function monthLabel(isoDate: string): string {
  return new Intl.DateTimeFormat('it', { month: 'long', year: 'numeric' }).format(
    new Date(`${isoDate}T00:00:00`),
  );
}
