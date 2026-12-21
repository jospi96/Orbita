package it.orbita.ecommerce.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Importi dell'ordine nella sua valuta, IVA inclusa; {@code vatTotal} e' l'IVA compresa nel totale. */
@Embeddable
public class OrderTotals {

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    /** Sconti sui prodotti e sulla spedizione, gia' tolti dal totale. */
    @Column(name = "discount_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal discount;

    @Column(name = "shipping_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal shipping;

    @Column(name = "payment_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal paymentFee;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "vat_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal vatTotal;

    @Column(name = "total_eur", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalEur;

    protected OrderTotals() {}

    public OrderTotals(
            BigDecimal subtotal,
            BigDecimal discount,
            BigDecimal shipping,
            BigDecimal paymentFee,
            BigDecimal total,
            BigDecimal vatTotal,
            BigDecimal totalEur) {
        this.subtotal = subtotal;
        this.discount = discount;
        this.shipping = shipping;
        this.paymentFee = paymentFee;
        this.total = total;
        this.vatTotal = vatTotal;
        this.totalEur = totalEur;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getShipping() {
        return shipping;
    }

    public BigDecimal getPaymentFee() {
        return paymentFee;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getVatTotal() {
        return vatTotal;
    }

    public BigDecimal getTotalEur() {
        return totalEur;
    }
}
