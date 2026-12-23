package it.orbita.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.PensionBase;
import it.orbita.payroll.model.PensionPeriod;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Fondo pensione a cui l'azienda versa contributi e TFR dei dipendenti iscritti. */
@Entity
@Table(name = "payroll_pension_fund")
public class PensionFund extends TenantScopedEntity {

    @Column(nullable = false, length = 150)
    private String name;

    /** Numero di iscrizione all'albo della COVIP. */
    @Column(name = "register_number", length = 20)
    private @Nullable String registerNumber;

    @Column(length = 34)
    private @Nullable String iban;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PensionBase base = PensionBase.BASE_PAY;

    /** Percentuali proposte a chi si iscrive. */
    @Column(name = "employee_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal employeePercent = BigDecimal.ZERO;

    @Column(name = "company_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal companyPercent = BigDecimal.ZERO;

    /** Parte del TFR che va al fondo. */
    @Column(name = "severance_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal severancePercent = new BigDecimal(100);

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PensionPeriod period = PensionPeriod.QUARTER;

    /** Giorno del mese dopo il periodo entro cui versare. */
    @Column(name = "due_day", nullable = false)
    private int dueDay = 16;

    /** Causale del bonifico, con i segnaposto {cf}, {azienda}, {anno} e {periodo}. */
    @Column(name = "reference_pattern", length = 140)
    private @Nullable String referencePattern;

    @Column(length = 1000)
    private @Nullable String notes;

    public PensionFund() {}

    public record Details(
            String name,
            @Nullable String registerNumber,
            @Nullable String iban,
            PensionBase base,
            BigDecimal employeePercent,
            BigDecimal companyPercent,
            BigDecimal severancePercent,
            PensionPeriod period,
            int dueDay,
            @Nullable String referencePattern,
            @Nullable String notes) {}

    public void update(Details details) {
        name = Strings.requireText(details.name(), "Nome del fondo");
        registerNumber = Strings.trimToNull(details.registerNumber());
        iban = Strings.trimToNull(details.iban());
        base = details.base();
        employeePercent = details.employeePercent();
        companyPercent = details.companyPercent();
        severancePercent = details.severancePercent();
        period = details.period();
        dueDay = details.dueDay();
        referencePattern = Strings.trimToNull(details.referencePattern());
        notes = Strings.trimToNull(details.notes());
    }

    public Details details() {
        return new Details(
                name,
                registerNumber,
                iban,
                base,
                employeePercent,
                companyPercent,
                severancePercent,
                period,
                dueDay,
                referencePattern,
                notes);
    }

    public String getName() {
        return name;
    }

    public PensionBase getBase() {
        return base;
    }

    public PensionPeriod getPeriod() {
        return period;
    }

    public int getDueDay() {
        return dueDay;
    }

    public @Nullable String getReferencePattern() {
        return referencePattern;
    }
}
