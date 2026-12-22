package it.orbita.billing.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Imponibile e imposta in euro per una aliquota. */
@Embeddable
public class VatSummary {

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;

    /** IVA di un altro paese UE (OSS): nella fattura elettronica la riga non ha imposta italiana. */
    @Column(name = "foreign_vat", nullable = false)
    private boolean foreignVat;

    @Column(length = 4)
    private @Nullable String nature;

    @Column(length = 100)
    private @Nullable String note;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal taxable;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal vat;

    protected VatSummary() {}

    public VatSummary(
            BigDecimal rate,
            boolean foreignVat,
            @Nullable String nature,
            @Nullable String note,
            BigDecimal taxable,
            BigDecimal vat) {
        this.rate = rate;
        this.foreignVat = foreignVat;
        this.nature = nature;
        this.note = note;
        this.taxable = taxable;
        this.vat = vat;
    }

    /** Stessa aliquota con il segno opposto, per gli storni del registro. */
    public VatSummary negated() {
        return new VatSummary(rate, foreignVat, nature, note, taxable.negate(), vat.negate());
    }

    public BigDecimal getGross() {
        return taxable.add(vat);
    }

    public BigDecimal getRate() {
        return rate;
    }

    public boolean isForeignVat() {
        return foreignVat;
    }

    public @Nullable String getNature() {
        return nature;
    }

    public @Nullable String getNote() {
        return note;
    }

    public BigDecimal getTaxable() {
        return taxable;
    }

    public BigDecimal getVat() {
        return vat;
    }
}
