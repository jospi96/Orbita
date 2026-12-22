package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.payroll.model.TaxRule;
import it.orbita.shared.entity.TenantScopedEntity;

/** Regole di contributi e imposte valide da una data. */
@Entity
@Table(name = "payroll_tax_rules")
public class TaxRules extends TenantScopedEntity {

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @ElementCollection
    @CollectionTable(name = "payroll_tax_amount", joinColumns = @JoinColumn(name = "rules_id"))
    @MapKeyColumn(name = "code", length = 40)
    @MapKeyEnumerated(EnumType.STRING)
    @Column(name = "amount", nullable = false, precision = 12, scale = 4)
    private Map<TaxRule, BigDecimal> amounts = new EnumMap<>(TaxRule.class);

    @ElementCollection
    @CollectionTable(name = "payroll_tax_bracket", joinColumns = @JoinColumn(name = "rules_id"))
    @OrderColumn(name = "position")
    private List<Bracket> taxBrackets = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "payroll_exempt_bracket", joinColumns = @JoinColumn(name = "rules_id"))
    @OrderColumn(name = "position")
    private List<Bracket> exemptBrackets = new ArrayList<>();

    protected TaxRules() {}

    public TaxRules(LocalDate validFrom) {
        this.validFrom = validFrom;
    }

    public void update(LocalDate from, Map<TaxRule, BigDecimal> values, List<Bracket> taxes, List<Bracket> exempt) {
        validFrom = from;
        amounts.clear();
        amounts.putAll(values);
        taxBrackets.clear();
        taxBrackets.addAll(taxes);
        exemptBrackets.clear();
        exemptBrackets.addAll(exempt);
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }

    /** Un valore aggiunto al programma dopo il salvataggio parte da quello iniziale. */
    public BigDecimal amount(TaxRule rule) {
        return amounts.getOrDefault(rule, rule.initial());
    }

    public List<Bracket> getTaxBrackets() {
        return List.copyOf(taxBrackets);
    }

    public List<Bracket> getExemptBrackets() {
        return List.copyOf(exemptBrackets);
    }
}
