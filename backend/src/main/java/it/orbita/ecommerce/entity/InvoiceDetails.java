package it.orbita.ecommerce.entity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

import org.jspecify.annotations.Nullable;

/**
 * Dati per la fattura chiesti al checkout. La fattura vera la emette la fatturazione (E7) quando
 * l'ordine e' pagato; qui restano solo i dati.
 */
@Embeddable
public class InvoiceDetails {

    /** Ragione sociale, oppure nome e cognome del privato. */
    @Column(name = "bill_name", length = 200)
    private String name;

    @Column(name = "bill_tax_code", length = 20)
    private @Nullable String taxCode;

    @Column(name = "bill_vat_id", length = 30)
    private @Nullable String vatId;

    @Column(name = "bill_sdi_code", length = 7)
    private @Nullable String sdiCode;

    @Column(name = "bill_pec", length = 200)
    private @Nullable String pec;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "line", column = @Column(name = "bill_line")),
        @AttributeOverride(name = "postalCode", column = @Column(name = "bill_postal_code")),
        @AttributeOverride(name = "city", column = @Column(name = "bill_city")),
        @AttributeOverride(name = "province", column = @Column(name = "bill_province")),
        @AttributeOverride(name = "country", column = @Column(name = "bill_country"))
    })
    private OrderAddress address;

    protected InvoiceDetails() {}

    public InvoiceDetails(
            String name,
            @Nullable String taxCode,
            @Nullable String vatId,
            @Nullable String sdiCode,
            @Nullable String pec,
            OrderAddress address) {
        this.name = name;
        this.taxCode = taxCode;
        this.vatId = vatId;
        this.sdiCode = sdiCode;
        this.pec = pec;
        this.address = address;
    }

    public String getName() {
        return name;
    }

    public @Nullable String getTaxCode() {
        return taxCode;
    }

    public @Nullable String getVatId() {
        return vatId;
    }

    public @Nullable String getSdiCode() {
        return sdiCode;
    }

    public @Nullable String getPec() {
        return pec;
    }

    public OrderAddress getAddress() {
        return address;
    }
}
