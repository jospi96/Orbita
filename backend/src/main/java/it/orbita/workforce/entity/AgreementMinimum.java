package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import it.orbita.shared.util.Strings;

/** Minimo mensile lordo di un livello, a tempo pieno, valido da una data in poi. */
@Embeddable
public class AgreementMinimum {

    @Column(name = "level_code", nullable = false, length = 20)
    private String level;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    protected AgreementMinimum() {}

    public AgreementMinimum(String level, LocalDate validFrom, BigDecimal amount) {
        this.level = Strings.requireText(level, "Livello");
        this.validFrom = validFrom;
        this.amount = amount;
    }

    public String getLevel() {
        return level;
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
