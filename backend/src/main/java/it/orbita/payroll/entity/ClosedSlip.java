package it.orbita.payroll.entity;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.payroll.model.SlipKind;
import it.orbita.shared.entity.TenantScopedEntity;

/** Cedolino di un mese chiuso, com'era in quel momento. */
@Entity
@Table(name = "payroll_closed_slip")
public class ClosedSlip extends TenantScopedEntity {

    @Column(name = "month_on", nullable = false, updatable = false)
    private LocalDate month;

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private SlipKind kind;

    /** Ordine nell'elenco del mese. */
    @Column(nullable = false, updatable = false)
    private int position;

    /** Cedolino, conti dell'anno e presenze, in JSON. */
    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String content;

    protected ClosedSlip() {}

    public ClosedSlip(LocalDate month, UUID employeeId, SlipKind kind, int position, String content) {
        this.month = month;
        this.employeeId = employeeId;
        this.kind = kind;
        this.position = position;
        this.content = content;
    }

    public LocalDate getMonth() {
        return month;
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public SlipKind getKind() {
        return kind;
    }

    public int getPosition() {
        return position;
    }

    public String getContent() {
        return content;
    }
}
