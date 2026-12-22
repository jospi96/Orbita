package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.AgreementRulesRepository;
import it.orbita.payroll.dao.TaxRulesRepository;
import it.orbita.payroll.entity.AgreementRules;
import it.orbita.payroll.entity.Bracket;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.model.TaxRule;

/** Trova le regole che valgono in un mese. */
@Service
@Transactional(readOnly = true)
class PayrollRulesServiceImpl {

    /** Da quando valgono le regole iniziali del programma. */
    static final LocalDate INITIAL = LocalDate.of(2026, 1, 1);

    private final TaxRulesRepository taxRules;
    private final AgreementRulesRepository agreementRules;

    PayrollRulesServiceImpl(TaxRulesRepository taxRules, AgreementRulesRepository agreementRules) {
        this.taxRules = taxRules;
        this.agreementRules = agreementRules;
    }

    /** Le ultime in vigore a inizio mese; per i mesi precedenti alla prima, la prima. */
    TaxRules taxRules(LocalDate month) {
        List<TaxRules> all = taxRules.findAllByOrderByValidFromDesc();
        return all.stream()
                .filter(rules -> !rules.getValidFrom().isAfter(month))
                .findFirst()
                .orElseGet(() -> all.isEmpty() ? initial() : all.getLast());
    }

    AgreementRules agreementRules(UUID agreementId) {
        return agreementRules.findByAgreementId(agreementId).orElseGet(() -> new AgreementRules(agreementId));
    }

    static TaxRules initial() {
        Map<TaxRule, BigDecimal> values = new EnumMap<>(TaxRule.class);
        for (TaxRule rule : TaxRule.values()) {
            values.put(rule, rule.initial());
        }
        TaxRules rules = new TaxRules(INITIAL);
        rules.update(
                INITIAL,
                values,
                List.of(bracket("28000", "23"), bracket("50000", "33"), new Bracket(null, new BigDecimal(43))),
                List.of(bracket("8500", "7.1"), bracket("15000", "5.3"), bracket("20000", "4.8")));
        return rules;
    }

    private static Bracket bracket(String upTo, String percent) {
        return new Bracket(new BigDecimal(upTo), new BigDecimal(percent));
    }
}
