package it.orbita.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Fattura di prestazioni chiesta da un altro modulo, in euro e senza IVA.
 *
 * @param subject causale
 * @param dueOn scadenza del bonifico
 */
public record ServiceInvoiceRequest(Party customer, String subject, LocalDate dueOn, Vat vat, List<Line> lines) {

    /** Intestatario; l'indirizzo e i codici si controllano prima di usare un numero. */
    public record Party(
            String name,
            @Nullable String taxCode,
            @Nullable String vatId,
            @Nullable String sdiCode,
            @Nullable String pec,
            String line,
            String postalCode,
            String city,
            @Nullable String province,
            String country) {}

    /** IVA di tutta la fattura; natura e riferimento servono con aliquota zero. */
    public record Vat(
            BigDecimal rate,
            @Nullable String nature,
            @Nullable String note) {}

    /**
     * @param unit unita' di misura, es. "ore"
     * @param purchaseOrder numero d'ordine del cliente
     */
    public record Line(
            String description,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            @Nullable String purchaseOrder) {}
}
