package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.BaseEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Cambio dall'euro (1 EUR = {@code rate} unita' della valuta), uguale per tutte le aziende. */
@Entity
@Table(name = "shop_exchange_rate")
public class ExchangeRate extends BaseEntity {

    @Column(nullable = false, length = 3, updatable = false, unique = true)
    private String currency;

    @Column(nullable = false, precision = 18, scale = 8)
    private BigDecimal rate;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(nullable = false, length = 20)
    private String source;

    protected ExchangeRate() {}

    public ExchangeRate(String currency, BigDecimal rate, LocalDate rateDate, String source) {
        this.currency = currency;
        update(rate, rateDate, source);
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public LocalDate getRateDate() {
        return rateDate;
    }

    public String getSource() {
        return source;
    }

    public final void update(BigDecimal rate, LocalDate rateDate, String source) {
        if (rate.signum() <= 0) {
            throw new DomainValidationException("Il cambio deve essere positivo");
        }
        this.rate = rate;
        this.rateDate = rateDate;
        this.source = source;
    }
}
