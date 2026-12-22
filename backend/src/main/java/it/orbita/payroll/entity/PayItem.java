package it.orbita.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.payroll.model.PayItemKind;
import it.orbita.payroll.model.PayItemUnit;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Voce di paga che si aggiunge a mano a un mese. */
@Entity
@Table(name = "payroll_item")
public class PayItem extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PayItemKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PayItemUnit unit;

    /** Quanta parte della paga oraria vale un'ora: 125 per uno straordinario al 25%. */
    @Column(name = "hourly_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal hourlyPercent = new BigDecimal(100);

    /** Entra nell'imponibile dei contributi. */
    @Column(nullable = false)
    private boolean contributed;

    /** Entra nell'imponibile IRPEF. */
    @Column(nullable = false)
    private boolean taxed;

    /** Conta per il TFR. */
    @Column(nullable = false)
    private boolean severance;

    @Column(nullable = false)
    private boolean active = true;

    public PayItem() {}

    public record Details(
            String name,
            PayItemKind kind,
            PayItemUnit unit,
            BigDecimal hourlyPercent,
            boolean contributed,
            boolean taxed,
            boolean severance,
            boolean active) {}

    public void update(Details details) {
        name = Strings.requireText(details.name(), "Nome");
        kind = details.kind();
        unit = details.unit();
        hourlyPercent = details.hourlyPercent();
        contributed = details.contributed();
        taxed = details.taxed();
        severance = details.severance();
        active = details.active();
    }

    public String getName() {
        return name;
    }

    public PayItemKind getKind() {
        return kind;
    }

    public PayItemUnit getUnit() {
        return unit;
    }

    public BigDecimal getHourlyPercent() {
        return hourlyPercent;
    }

    public boolean isContributed() {
        return contributed;
    }

    public boolean isTaxed() {
        return taxed;
    }

    public boolean isSeverance() {
        return severance;
    }

    public boolean isActive() {
        return active;
    }
}
