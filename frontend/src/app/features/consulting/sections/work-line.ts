import { WorkUnit } from './labels';

/** Riga di offerta o commessa mentre la si scrive. */
export interface WorkLine {
  id?: string;
  employeeId?: string;
  description: string;
  unit: WorkUnit;
  rate: number | null;
  quantity: number | null;
  startsOn: string;
  endsOn: string;
  /** Parte del tempo della persona prevista su questa riga; vuota = si ricava dal budget. */
  allocationPercent?: number | null;
  /** Ore mandate o approvate, e le stesse nell'unità del budget. */
  usedHours?: number;
  used?: number | null;
}

export function emptyLine(): WorkLine {
  return { description: '', unit: 'DAY', rate: null, quantity: null, startsOn: '', endsOn: '' };
}

/** Totale al centesimo, come lo calcola il server. */
export function lineTotal(line: WorkLine): number {
  return Math.round(((line.rate ?? 0) * (line.quantity ?? 0) + Number.EPSILON) * 100) / 100;
}

export function linesTotal(lines: readonly WorkLine[]): number {
  return lines.reduce((sum, line) => sum + lineTotal(line), 0);
}

/** "8 di 10 (80%)", oppure le sole ore se il budget non è in ore o giornate. */
export function usedLabel(line: WorkLine): string {
  const number = new Intl.NumberFormat('it', { maximumFractionDigits: 2 });
  if (line.used === null || line.used === undefined) {
    return line.usedHours ? `${number.format(line.usedHours)} ore` : '';
  }
  const percent = line.quantity ? ` (${Math.round((line.used / line.quantity) * 100)}%)` : '';
  return `${number.format(line.used)} di ${number.format(line.quantity ?? 0)}${percent}`;
}
