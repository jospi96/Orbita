package it.orbita.consulting.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** IVA delle prestazioni: aliquota e, se e' zero, codice natura con il riferimento di legge. */
@Embeddable
public class ServiceVat {

    @Column(name = "vat_rate", precision = 5, scale = 2)
    private BigDecimal rate;

    @Column(name = "vat_nature", length = 4)
    private @Nullable String nature;

    @Column(name = "vat_note", length = 100)
    private @Nullable String note;

    protected ServiceVat() {}

    public ServiceVat(BigDecimal rate, @Nullable String nature, @Nullable String note) {
        this.rate = rate;
        this.nature = nature;
        this.note = note;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public @Nullable String getNature() {
        return nature;
    }

    public @Nullable String getNote() {
        return note;
    }
}
