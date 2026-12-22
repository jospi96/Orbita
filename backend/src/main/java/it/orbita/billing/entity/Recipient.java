package it.orbita.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Cliente intestatario del documento. */
@Embeddable
public class Recipient {

    @Column(name = "recipient_name", nullable = false, length = 200)
    private String name;

    @Column(name = "recipient_tax_code", length = 20)
    private @Nullable String taxCode;

    /** Per l'estero comprende il prefisso del paese. */
    @Column(name = "recipient_vat_id", length = 30)
    private @Nullable String vatId;

    @Column(name = "recipient_sdi_code", length = 7)
    private @Nullable String sdiCode;

    @Column(name = "recipient_pec", length = 200)
    private @Nullable String pec;

    @Column(name = "recipient_line", nullable = false, length = 300)
    private String line;

    @Column(name = "recipient_postal_code", nullable = false, length = 20)
    private String postalCode;

    @Column(name = "recipient_city", nullable = false, length = 100)
    private String city;

    @Column(name = "recipient_province", length = 50)
    private @Nullable String province;

    @Column(name = "recipient_country", nullable = false, length = 2)
    private String country;

    protected Recipient() {}

    public Recipient(
            String name,
            @Nullable String taxCode,
            @Nullable String vatId,
            @Nullable String sdiCode,
            @Nullable String pec,
            Address address) {
        this.name = name;
        this.taxCode = taxCode;
        this.vatId = vatId;
        this.sdiCode = sdiCode;
        this.pec = pec;
        this.line = address.line();
        this.postalCode = address.postalCode();
        this.city = address.city();
        this.province = address.province();
        this.country = address.country();
    }

    public record Address(
            String line,
            String postalCode,
            String city,
            @Nullable String province,
            String country) {}

    public boolean isItalian() {
        return country.equals("IT");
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

    public String getLine() {
        return line;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCity() {
        return city;
    }

    public @Nullable String getProvince() {
        return province;
    }

    public String getCountry() {
        return country;
    }
}
