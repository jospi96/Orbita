package it.orbita.payroll.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Regole valide da una data.
 *
 * @param id nullo per quelle iniziali del programma, mai modificate
 */
public record TaxRulesResponse(
        @Nullable UUID id,
        LocalDate validFrom,
        List<RuleAmount> amounts,
        List<BracketDto> taxBrackets,
        List<BracketDto> exemptBrackets) {}
