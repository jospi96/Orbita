import { AgreementMinimumDto, AgreementResponse } from '@core/api/generated/models';

/** Livelli di un contratto nazionale, nell'ordine in cui sono scritti. */
export function levelsOf(agreement: AgreementResponse): string[] {
  return [...new Set(agreement.minimums.map((m) => m.level))];
}

/** Minimo in vigore nel giorno indicato (`aaaa-mm-gg`); nullo se il livello parte più avanti. */
export function minimumOn(
  agreement: AgreementResponse,
  level: string,
  day: string,
): AgreementMinimumDto | null {
  return agreement.minimums
    .filter((m) => m.level === level && m.validFrom <= day)
    .reduce<AgreementMinimumDto | null>(
      (best, m) => (best && best.validFrom >= m.validFrom ? best : m),
      null,
    );
}
