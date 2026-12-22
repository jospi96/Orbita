package it.orbita.payroll.dto;

import java.util.List;
import java.util.UUID;

/** Regole del cedolino di un contratto nazionale. */
public record AgreementRulesResponse(UUID agreementId, String agreementName, List<RuleAmount> amounts) {}
