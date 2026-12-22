package it.orbita.consulting.util;

import java.time.LocalDate;
import java.time.YearMonth;

/** Scadenza di una fattura dalle condizioni di pagamento del cliente. */
public final class PaymentTerms {

    private static final int COMMERCIAL_MONTH = 30;

    private PaymentTerms() {}

    /**
     * Giorni dalla data della fattura, oppure dalla fine del suo mese. "30 giorni fine mese" vuol dire
     * fine del mese dopo: i multipli di 30 si contano in mesi, come si usa in commercio.
     */
    public static LocalDate dueOn(LocalDate issuedOn, int days, boolean endOfMonth) {
        if (!endOfMonth) {
            return issuedOn.plusDays(days);
        }
        YearMonth month = YearMonth.from(issuedOn);
        return days % COMMERCIAL_MONTH == 0
                ? month.plusMonths(days / COMMERCIAL_MONTH).atEndOfMonth()
                : month.atEndOfMonth().plusDays(days);
    }
}
