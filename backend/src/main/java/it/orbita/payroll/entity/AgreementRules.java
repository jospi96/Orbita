package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;

import it.orbita.payroll.model.AgreementRule;
import it.orbita.shared.entity.TenantScopedEntity;

/** Regole del cedolino per chi ha un certo contratto nazionale. */
@Entity
@Table(name = "payroll_agreement_rules")
public class AgreementRules extends TenantScopedEntity {

    @Column(name = "agreement_id", nullable = false, updatable = false)
    private UUID agreementId;

    @ElementCollection
    @CollectionTable(name = "payroll_agreement_amount", joinColumns = @JoinColumn(name = "rules_id"))
    @MapKeyColumn(name = "code", length = 40)
    @MapKeyEnumerated(EnumType.STRING)
    @Column(name = "amount", nullable = false, precision = 12, scale = 4)
    private Map<AgreementRule, BigDecimal> amounts = new EnumMap<>(AgreementRule.class);

    protected AgreementRules() {}

    public AgreementRules(UUID agreementId) {
        this.agreementId = agreementId;
    }

    public void update(Map<AgreementRule, BigDecimal> values) {
        amounts.clear();
        amounts.putAll(values);
    }

    public UUID getAgreementId() {
        return agreementId;
    }

    public BigDecimal amount(AgreementRule rule) {
        return amounts.getOrDefault(rule, rule.initial());
    }
}
