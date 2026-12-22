package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Nota spese riaddebitata al cliente in una fattura. */
@Embeddable
public class InvoicedExpense {

    @Column(name = "report_id", nullable = false)
    private UUID reportId;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    protected InvoicedExpense() {}

    public InvoicedExpense(UUID reportId, UUID projectId, BigDecimal amount) {
        this.reportId = reportId;
        this.projectId = projectId;
        this.amount = amount;
    }

    public UUID getReportId() {
        return reportId;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
