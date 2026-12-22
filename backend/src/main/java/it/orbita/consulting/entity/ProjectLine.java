package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.WorkUnit;
import it.orbita.consulting.util.Amounts;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/** Consulente o attivita' di una commessa, con tariffa e budget, IVA esclusa. */
@Entity
@Table(name = "consulting_project_line")
public class ProjectLine extends TenantScopedEntity {

    @Column(nullable = false)
    private int position;

    @Column(name = "employee_id")
    private @Nullable UUID employeeId;

    @Column(nullable = false, length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private WorkUnit unit;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal rate;

    /** Quantita' prevista nell'unita' della riga: ore, giornate, mesi. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal budget;

    @Column(name = "starts_on")
    private @Nullable LocalDate startsOn;

    /** Ultimo giorno di lavoro, o data della consegna se l'importo e' a corpo. */
    @Column(name = "ends_on")
    private @Nullable LocalDate endsOn;

    /** Parte del tempo della persona prevista su questa riga; nulla = si ricava dal budget. */
    @Column(name = "allocation_percent")
    private @Nullable Integer allocationPercent;

    protected ProjectLine() {}

    public ProjectLine(int position, Terms terms) {
        update(position, terms);
    }

    public record Terms(
            @Nullable UUID employeeId,
            String description,
            WorkUnit unit,
            BigDecimal rate,
            BigDecimal budget,
            @Nullable LocalDate startsOn,
            @Nullable LocalDate endsOn,
            @Nullable Integer allocationPercent) {}

    public final void update(int newPosition, Terms terms) {
        if (terms.startsOn() != null && terms.endsOn() != null && terms.endsOn().isBefore(terms.startsOn())) {
            throw new DomainValidationException("La fine del periodo non puo' precedere l'inizio");
        }
        position = newPosition;
        employeeId = terms.employeeId();
        description = Strings.requireText(terms.description(), "Descrizione");
        unit = terms.unit();
        rate = terms.rate();
        budget = terms.budget();
        startsOn = terms.startsOn();
        endsOn = terms.endsOn();
        allocationPercent = terms.allocationPercent();
    }

    public BigDecimal total() {
        return Amounts.total(rate, budget);
    }

    public @Nullable UUID getEmployeeId() {
        return employeeId;
    }

    public String getDescription() {
        return description;
    }

    public WorkUnit getUnit() {
        return unit;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public BigDecimal getBudget() {
        return budget;
    }

    public @Nullable LocalDate getStartsOn() {
        return startsOn;
    }

    public @Nullable LocalDate getEndsOn() {
        return endsOn;
    }

    public @Nullable Integer getAllocationPercent() {
        return allocationPercent;
    }
}
