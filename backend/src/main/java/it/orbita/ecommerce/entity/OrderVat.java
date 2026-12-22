package it.orbita.ecommerce.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.VatTreatment;

/** Parte di un ordine o di un rimborso con la stessa aliquota, nella valuta dell'ordine, IVA compresa. */
@Embeddable
public class OrderVat {

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal gross;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal vat;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VatTreatment treatment;

    /** Codice natura della fattura elettronica, quando la regola del paese ne prevede uno. */
    @Column(length = 4)
    private @Nullable String nature;

    /** Riferimento normativo da scrivere in fattura. */
    @Column(length = 100)
    private @Nullable String note;

    protected OrderVat() {}

    public OrderVat(
            BigDecimal rate,
            BigDecimal gross,
            BigDecimal vat,
            VatTreatment treatment,
            @Nullable String nature,
            @Nullable String note) {
        this.rate = rate;
        this.gross = gross;
        this.vat = vat;
        this.treatment = treatment;
        this.nature = nature;
        this.note = note;
    }

    /** Stessa aliquota e stessa regola, con un altro importo. */
    public OrderVat withAmounts(BigDecimal newGross, BigDecimal newVat) {
        return new OrderVat(rate, newGross, newVat, treatment, nature, note);
    }

    public BigDecimal getRate() {
        return rate;
    }

    public BigDecimal getGross() {
        return gross;
    }

    public BigDecimal getVat() {
        return vat;
    }

    public VatTreatment getTreatment() {
        return treatment;
    }

    public @Nullable String getNature() {
        return nature;
    }

    public @Nullable String getNote() {
        return note;
    }
}
