package it.orbita.ecommerce.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Indirizzo copiato sull'ordine (spedizione o fatturazione). Il paese e' un codice ISO a due lettere. */
@Embeddable
public class OrderAddress {

    @Column(name = "line", length = 300)
    private String line;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "province", length = 50)
    private @Nullable String province;

    @Column(name = "country", length = 2)
    private String country;

    protected OrderAddress() {}

    public OrderAddress(String line, String postalCode, String city, @Nullable String province, String country) {
        this.line = line;
        this.postalCode = postalCode;
        this.city = city;
        this.province = province;
        this.country = country;
    }

    /** Un marketplace puo' dare solo una parte dell'indirizzo. */
    public boolean isComplete() {
        return !line.isBlank() && !postalCode.isBlank() && !city.isBlank();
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
