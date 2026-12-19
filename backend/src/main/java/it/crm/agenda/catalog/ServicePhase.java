package it.crm.agenda.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Fase di un servizio. {@code occupiesOperator = false} indica un tempo di posa in cui
 * l'operatore e' libero (usato dalla fase 2 della roadmap; nell'MVP l'operatore resta occupato).
 */
@Embeddable
public class ServicePhase {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "occupies_operator", nullable = false)
    private boolean occupiesOperator = true;

    protected ServicePhase() {
    }

    public ServicePhase(String name, int durationMinutes, boolean occupiesOperator) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("La durata della fase deve essere positiva");
        }
        this.name = name;
        this.durationMinutes = durationMinutes;
        this.occupiesOperator = occupiesOperator;
    }

    public String getName() { return name; }
    public int getDurationMinutes() { return durationMinutes; }
    public boolean isOccupiesOperator() { return occupiesOperator; }
}
