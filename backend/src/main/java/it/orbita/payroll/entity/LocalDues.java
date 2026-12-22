package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/** Addizionali che una persona deve in un anno, a rate: saldi dell'anno prima e acconto comunale. */
@Entity
@Table(name = "payroll_local_dues")
public class LocalDues extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(name = "pay_year", nullable = false, updatable = false)
    private int year;

    @Column(name = "region_due", nullable = false, precision = 10, scale = 2)
    private BigDecimal region = BigDecimal.ZERO;

    @Column(name = "town_due", nullable = false, precision = 10, scale = 2)
    private BigDecimal town = BigDecimal.ZERO;

    @Column(name = "town_advance", nullable = false, precision = 10, scale = 2)
    private BigDecimal townAdvance = BigDecimal.ZERO;

    protected LocalDues() {}

    public LocalDues(UUID employeeId, int year) {
        this.employeeId = employeeId;
        this.year = year;
    }

    public void update(BigDecimal newRegion, BigDecimal newTown, BigDecimal newAdvance) {
        region = newRegion;
        town = newTown;
        townAdvance = newAdvance;
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public int getYear() {
        return year;
    }

    public BigDecimal getRegion() {
        return region;
    }

    public BigDecimal getTown() {
        return town;
    }

    public BigDecimal getTownAdvance() {
        return townAdvance;
    }
}
