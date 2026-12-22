package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.model.ExpenseKind;

/** Spesa di una nota: un importo, o dei chilometri con l'auto propria. */
@Entity
@Table(name = "workforce_expense_item")
public class ExpenseItem extends TenantScopedEntity {

    @Column(nullable = false)
    private int position;

    @Column(name = "day_on", nullable = false)
    private LocalDate day;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenseKind kind;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(precision = 8, scale = 1)
    private @Nullable BigDecimal km;

    /** Pagata con carta, bonifico o altro mezzo tracciabile. */
    @Column(nullable = false)
    private boolean traceable;

    /** Da riaddebitare al cliente. */
    @Column(nullable = false)
    private boolean rebillable;

    protected ExpenseItem() {}

    ExpenseItem(int position, Data data) {
        update(position, data);
    }

    public record Data(
            LocalDate day,
            ExpenseKind kind,
            String description,
            BigDecimal amount,
            @Nullable BigDecimal km,
            boolean traceable,
            boolean rebillable) {}

    final void update(int newPosition, Data data) {
        position = newPosition;
        day = data.day();
        kind = data.kind();
        description = Strings.requireText(data.description(), "Descrizione");
        amount = data.amount();
        km = data.km();
        traceable = data.traceable();
        rebillable = data.rebillable();
    }

    public LocalDate getDay() {
        return day;
    }

    public ExpenseKind getKind() {
        return kind;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public @Nullable BigDecimal getKm() {
        return km;
    }

    public boolean isTraceable() {
        return traceable;
    }

    public boolean isRebillable() {
        return rebillable;
    }
}
