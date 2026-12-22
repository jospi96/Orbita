package it.orbita.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Dati fiscali dell'azienda; ogni documento ne tiene una copia. La sede e' sempre in Italia. */
@Embeddable
public class Seller {

    @Column(name = "seller_name", nullable = false, length = 80)
    private String name;

    /** Undici cifre, senza il prefisso IT. */
    @Column(name = "seller_vat_id", nullable = false, length = 11)
    private String vatId;

    @Column(name = "seller_tax_code", length = 16)
    private @Nullable String taxCode;

    /** Regime fiscale, es. RF01 ordinario, RF19 forfettario. */
    @Column(name = "seller_regime", nullable = false, length = 4)
    private String regime;

    @Column(name = "seller_line", nullable = false, length = 60)
    private String line;

    @Column(name = "seller_postal_code", nullable = false, length = 5)
    private String postalCode;

    @Column(name = "seller_city", nullable = false, length = 60)
    private String city;

    @Column(name = "seller_province", nullable = false, length = 2)
    private String province;

    /** Provincia dell'ufficio del registro imprese; con il numero REA, se l'azienda e' iscritta. */
    @Column(name = "seller_rea_office", length = 2)
    private @Nullable String reaOffice;

    @Column(name = "seller_rea_number", length = 20)
    private @Nullable String reaNumber;

    protected Seller() {}

    public Seller(Identity identity, Address address, @Nullable String reaOffice, @Nullable String reaNumber) {
        this.name = identity.name();
        this.vatId = identity.vatId();
        this.taxCode = identity.taxCode();
        this.regime = identity.regime();
        this.line = address.line();
        this.postalCode = address.postalCode();
        this.city = address.city();
        this.province = address.province();
        this.reaOffice = reaOffice;
        this.reaNumber = reaNumber;
    }

    public record Identity(
            String name, String vatId, @Nullable String taxCode, String regime) {}

    public record Address(String line, String postalCode, String city, String province) {}

    public String getName() {
        return name;
    }

    public String getVatId() {
        return vatId;
    }

    public @Nullable String getTaxCode() {
        return taxCode;
    }

    public String getRegime() {
        return regime;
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

    public String getProvince() {
        return province;
    }

    public @Nullable String getReaOffice() {
        return reaOffice;
    }

    public @Nullable String getReaNumber() {
        return reaNumber;
    }
}
