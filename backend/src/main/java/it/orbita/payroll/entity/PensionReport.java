package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Distinta di un periodo gia' mandata al fondo pensione. */
@Entity
@Table(name = "payroll_pension_report")
public class PensionReport extends TenantScopedEntity {

    @Column(name = "fund_id", nullable = false, updatable = false)
    private UUID fundId;

    /** Primo giorno del periodo. */
    @Column(name = "from_on", nullable = false, updatable = false)
    private LocalDate from;

    @Column(name = "sent_on", nullable = false)
    private LocalDate sentOn;

    @Column(name = "sent_by", length = 150)
    private @Nullable String sentBy;

    /** Totale di quando e' stata mandata: se poi cambia, si vede. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    protected PensionReport() {}

    public PensionReport(UUID fundId, LocalDate from) {
        this.fundId = fundId;
        this.from = from;
    }

    public void sent(LocalDate day, @Nullable String by, BigDecimal amount) {
        sentOn = day;
        sentBy = by;
        total = amount;
    }

    public UUID getFundId() {
        return fundId;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getSentOn() {
        return sentOn;
    }

    public @Nullable String getSentBy() {
        return sentBy;
    }

    public BigDecimal getTotal() {
        return total;
    }
}
