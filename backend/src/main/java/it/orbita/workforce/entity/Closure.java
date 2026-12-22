package it.orbita.workforce.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import it.orbita.shared.util.Strings;

/** Giorno in cui l'azienda non lavora, oltre alle feste nazionali: patrono, chiusura collettiva. */
@Embeddable
public class Closure {

    @Column(name = "day_on", nullable = false)
    private LocalDate day;

    @Column(nullable = false, length = 100)
    private String name;

    protected Closure() {}

    public Closure(LocalDate day, String name) {
        this.day = day;
        this.name = Strings.requireText(name, "Nome della festa");
    }

    public LocalDate getDay() {
        return day;
    }

    public String getName() {
        return name;
    }
}
