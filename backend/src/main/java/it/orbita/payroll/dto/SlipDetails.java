package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.dto.LeaveStatement;
import it.orbita.workforce.dto.SeniorityStatus;

/**
 * Dati che completano il prospetto di paga; gli importi mensili sono in proporzione all'orario.
 *
 * @param endsOn fine del contratto, se ne ha una
 * @param basePay paga base mensile
 * @param taxDays giorni per cui spettano le detrazioni
 * @param seniority scatti di anzianita'; nullo se il contratto nazionale non ne prevede
 * @param vacation ferie a fine mese; nulle se non sono ancora contate
 * @param permits permessi a fine mese; nulli se non sono ancora contati
 */
public record SlipDetails(
        @Nullable LocalDate endsOn,
        BigDecimal basePay,
        BigDecimal seniorityPay,
        BigDecimal superminimum,
        int taxDays,
        @Nullable SeniorityStatus seniority,
        @Nullable LeaveStatement vacation,
        @Nullable LeaveStatement permits,
        SlipYear year) {}
