package it.orbita.payroll.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import it.orbita.shared.entity.TenantScopedEntity;

/** Libro unico di un mese chiuso, conservato com'e' stato stampato. */
@Entity
@Table(name = "payroll_register")
public class WorkRegister extends TenantScopedEntity {

    @Column(name = "month_on", nullable = false, updatable = false)
    private LocalDate month;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(nullable = false, updatable = false)
    private byte[] content;

    protected WorkRegister() {}

    public WorkRegister(LocalDate month, byte[] content) {
        this.month = month;
        this.content = content;
    }

    public LocalDate getMonth() {
        return month;
    }

    public byte[] getContent() {
        return content;
    }
}
