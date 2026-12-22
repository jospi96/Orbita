package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.BillingHold;
import it.orbita.consulting.model.WorkUnit;

/**
 * Lavoro da fatturare, senza IVA.
 *
 * @param key da rimandare per emettere la fattura
 * @param month mese del lavoro; nullo se a corpo
 * @param hours ore approvate, se si fattura a ore o giornate
 * @param suggested falso se va scelta a mano: non e' chiaro che sia ora di fatturarla
 * @param hold perche' non si puo' ancora fatturare
 */
public record InvoiceProposalLine(
        String key,
        UUID projectId,
        String project,
        @Nullable String purchaseOrder,
        String description,
        @Nullable String employeeName,
        @Nullable LocalDate month,
        WorkUnit unit,
        BigDecimal quantity,
        BigDecimal rate,
        BigDecimal amount,
        @Nullable BigDecimal hours,
        boolean suggested,
        @Nullable BillingHold hold) {}
