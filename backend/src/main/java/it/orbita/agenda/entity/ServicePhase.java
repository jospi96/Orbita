package it.orbita.agenda.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Fase di un servizio. {@code occupiesOperator = false} indica un tempo di posa in cui
 * l'operatore e' libero (usato in una fase successiva della roadmap; ora l'operatore resta occupato).
 */
@Embeddable
public class ServicePhase {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "occupies_operator", nullable = false)
    private boolean occupiesOperator = true;

    protected ServicePhase() {}

    public ServicePhase(String name, int durationMinutes, boolean occupiesOperator) {
        if (durationMinutes <= 0) {
            throw new DomainValidationException("La durata della fase deve essere positiva");
        }
        this.name = Strings.requireText(name, "Nome della fase");
        this.durationMinutes = durationMinutes;
        this.occupiesOperator = occupiesOperator;
    }

    public String getName() {
        return name;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public boolean isOccupiesOperator() {
        return occupiesOperator;
    }
}
