package it.orbita.payroll.entity;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Mese dei cedolini chiuso. Un mese aperto non ha una riga. */
@Entity
@Table(name = "payroll_month")
public class PayrollMonth extends TenantScopedEntity {

    /** Primo giorno del mese. */
    @Column(name = "month_on", nullable = false, updatable = false)
    private LocalDate month;

    /** Falso se il mese e' di prova, prima dell'inizio ufficiale scelto dall'azienda. */
    @Column(nullable = false, updatable = false)
    private boolean official;

    @Column(name = "closed_at", nullable = false, updatable = false)
    private Instant closedAt;

    @Column(name = "closed_by", length = 150, updatable = false)
    private @Nullable String closedBy;

    @Column(name = "published_at")
    private @Nullable Instant publishedAt;

    /** Primo foglio del Libro unico di questo mese; zero nei mesi di prova. */
    @Column(name = "first_sheet", nullable = false)
    private int firstSheet;

    @Column(nullable = false)
    private int sheets;

    protected PayrollMonth() {}

    public PayrollMonth(LocalDate month, boolean official, Instant closedAt, @Nullable String closedBy) {
        this.month = month.withDayOfMonth(1);
        this.official = official;
        this.closedAt = closedAt;
        this.closedBy = closedBy;
    }

    public void number(int first, int count) {
        firstSheet = first;
        sheets = count;
    }

    public void publish(Instant now) {
        if (publishedAt == null) {
            publishedAt = now;
        }
    }

    public boolean isPublished() {
        return publishedAt != null;
    }

    public LocalDate getMonth() {
        return month;
    }

    public boolean isOfficial() {
        return official;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public @Nullable String getClosedBy() {
        return closedBy;
    }

    public @Nullable Instant getPublishedAt() {
        return publishedAt;
    }

    public int getFirstSheet() {
        return firstSheet;
    }

    public int getSheets() {
        return sheets;
    }
}
