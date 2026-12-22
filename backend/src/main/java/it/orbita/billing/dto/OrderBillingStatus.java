package it.orbita.billing.dto;

import org.jspecify.annotations.Nullable;

/**
 * Come e' finita in contabilita' la vendita di un ordine.
 *
 * @param invoice la fattura, se c'e'
 * @param receipt se e' tra i corrispettivi
 * @param issue perche' il documento non e' uscito, se c'e' un problema da sistemare
 */
public record OrderBillingStatus(
        @Nullable DocumentSummaryResponse invoice,
        boolean receipt,
        @Nullable String issue) {}
