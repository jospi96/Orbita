package it.orbita.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Scaglione: vale fino a {@code upTo} compreso, o senza limite se manca. */
@Embeddable
public class Bracket {

    @Column(name = "up_to", precision = 12, scale = 2)
    private @Nullable BigDecimal upTo;

    @Column(name = "percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal percent;

    protected Bracket() {}

    public Bracket(@Nullable BigDecimal upTo, BigDecimal percent) {
        this.upTo = upTo;
        this.percent = percent;
    }

    public @Nullable BigDecimal getUpTo() {
        return upTo;
    }

    public BigDecimal getPercent() {
        return percent;
    }
}
