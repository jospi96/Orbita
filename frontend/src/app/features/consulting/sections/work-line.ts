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
