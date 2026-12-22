import {
  ExpenseItemRequest,
  ExpenseReportRequest,
  ExpenseReportResponse,
  ExpenseSettingsDto,
} from '@core/api/generated/models';
import { ExpenseKind, TripArea } from '@shared/util/expense-labels';

/** Spesa mentre la si scrive. `file` è la ricevuta scelta e non ancora caricata. */
export interface ItemDraft {
  id?: string;
  day: string;
  kind: ExpenseKind;
  description: string;
  amount: number | null;
  km: number | null;
  traceable: boolean;
  rebillable: boolean;
  receiptName: string | null;
  file: File | null;
}

/** Nota spese mentre la si scrive. */
export interface ReportDraft {
  title: string;
  area: TripArea;
  destination: string;
  startsOn: string;
  endsOn: string;
  targetId: string;
  allowanceDays: number;
  items: ItemDraft[];
}

export function newItem(day: string): ItemDraft {
  return {
    day,
    kind: 'TRANSPORT',
    description: '',
    amount: null,
    km: null,
    traceable: true,
    rebillable: false,
    receiptName: null,
    file: null,
  };
}

export function toDraft(report: ExpenseReportResponse | null, today: string): ReportDraft {
  if (!report) {
    return {
      title: '',
      area: 'NONE',
      destination: '',
      startsOn: today,
      endsOn: today,
      targetId: '',
      allowanceDays: 0,
      items: [newItem(today)],
    };
  }
  return {
    title: report.title,
    area: report.area,
    destination: report.destination ?? '',
    startsOn: report.startsOn,
    endsOn: report.endsOn,
    targetId: report.targetId ?? '',
    allowanceDays: report.allowanceDays,
    items: report.items.map((item) => ({ ...item, file: null })),
  };
}

/** Cambia il periodo: la fine non precede l'inizio e le spese restano dentro. */
export function withPeriod(
  draft: ReportDraft,
  period: { startsOn?: string; endsOn?: string },
): ReportDraft {
  const startsOn = period.startsOn ?? draft.startsOn;
  let endsOn = period.endsOn ?? draft.endsOn;
  if (endsOn < startsOn) {
    endsOn = startsOn;
  }
  const allowanceDays = Math.min(draft.allowanceDays, tripDays({ startsOn, endsOn }));
  const items = draft.items.map((item) => ({
    ...item,
    day: item.day < startsOn ? startsOn : item.day > endsOn ? endsOn : item.day,
  }));
  return { ...draft, startsOn, endsOn, allowanceDays, items };
}

/** Giorni di calendario della trasferta, estremi compresi. */
export function tripDays(draft: Pick<ReportDraft, 'startsOn' | 'endsOn'>): number {
  const days = (Date.parse(draft.endsOn) - Date.parse(draft.startsOn)) / 86_400_000 + 1;
  return Number.isFinite(days) ? Math.max(0, days) : 0;
}

export function dailyAllowance(area: TripArea, rules: ExpenseSettingsDto): number {
  switch (area) {
    case 'ITALY':
      return rules.allowanceItaly;
    case 'ABROAD':
      return rules.allowanceAbroad;
    default:
      return 0;
  }
}

/** Totale previsto: quello che vale lo calcola il server. */
export function draftTotal(draft: ReportDraft, rules: ExpenseSettingsDto): number {
  const items = draft.items.map((item) =>
    item.kind === 'CAR' ? (item.km ?? 0) * (rules.mileageRate ?? 0) : (item.amount ?? 0),
  );
  return items.reduce(
    (sum, amount) => sum + Math.round(amount * 100) / 100,
    draft.allowanceDays * dailyAllowance(draft.area, rules),
  );
}

export function toRequest(draft: ReportDraft): ExpenseReportRequest {
  const trip = draft.area !== 'NONE';
  return {
    title: draft.title.trim(),
    area: draft.area,
    destination: (trip && draft.destination.trim()) || undefined,
    startsOn: draft.startsOn,
    endsOn: draft.endsOn,
    targetId: draft.targetId || undefined,
    allowanceDays: trip ? draft.allowanceDays : 0,
    items: draft.items.map((item) => toItem(item, !!draft.targetId)),
  };
}

function toItem(item: ItemDraft, onProject: boolean): ExpenseItemRequest {
  const car = item.kind === 'CAR';
  return {
    id: item.id,
    day: item.day,
    kind: item.kind,
    description: item.description.trim(),
    amount: car ? undefined : (item.amount ?? undefined),
    km: car ? (item.km ?? undefined) : undefined,
    traceable: item.traceable,
    rebillable: onProject && item.rebillable,
  };
}
