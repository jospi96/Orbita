import { SlipSummary } from '@core/api/generated/models';

export type SlipKind = SlipSummary['kind'];

const SUFFIX: Record<SlipKind, string> = {
  ORDINARY: '',
  THIRTEENTH: ' (tredicesima)',
  FOURTEENTH: ' (quattordicesima)',
};

/** Testo da aggiungere al nome quando il cedolino non è quello normale del mese. */
export function kindSuffix(kind: SlipKind): string {
  return SUFFIX[kind];
}
