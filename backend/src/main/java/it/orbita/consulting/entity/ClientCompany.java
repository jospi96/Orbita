package it.orbita.consulting.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Azienda a cui si vendono le consulenze, con i dati per la fattura e i referenti. */
@Entity
@Table(name = "consulting_client")
public class ClientCompany extends TenantScopedEntity {

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "vat_id", length = 30)
    private @Nullable String vatId;

    @Column(name = "tax_code", length = 20)
    private @Nullable String taxCode;

    @Column(name = "sdi_code", length = 7)
    private @Nullable String sdiCode;

    @Column(length = 200)
    private @Nullable String pec;

    @Column(length = 300)
    private @Nullable String line;

    @Column(name = "postal_code", length = 20)
    private @Nullable String postalCode;

    @Column(length = 100)
    private @Nullable String city;

    @Column(length = 50)
    private @Nullable String province;

    @Column(nullable = false, length = 2)
    private String country = "IT";

    @Column(name = "payment_days", nullable = false)
    private int paymentDays;

    /** I giorni di pagamento si contano dalla fine del mese della fattura. */
    @Column(name = "end_of_month", nullable = false)
    private boolean endOfMonth;

    /** Nulla = quella delle impostazioni. */
    @Embedded
    private @Nullable ServiceVat vat;

    @Column(length = 2000)
    private @Nullable String notes;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection
    @CollectionTable(name = "consulting_client_contact", joinColumns = @JoinColumn(name = "client_id"))
    @OrderColumn(name = "position")
    private List<ClientContact> contacts = new ArrayList<>();

    /** Dati fiscali, gia' controllati. */
    public record TaxDetails(
            @Nullable String vatId,
            @Nullable String taxCode,
            @Nullable String sdiCode,
            @Nullable String pec) {}

    public record Address(
            @Nullable String line,
            @Nullable String postalCode,
            @Nullable String city,
            @Nullable String province,
            String country) {}

    public void describe(String newName, @Nullable String newNotes, boolean newActive) {
        name = Strings.requireText(newName, "Ragione sociale");
        notes = Strings.trimToNull(newNotes);
        active = newActive;
    }

    public void invoiceTo(TaxDetails tax, Address address) {
        vatId = tax.vatId();
        taxCode = tax.taxCode();
        sdiCode = tax.sdiCode();
        pec = tax.pec();
        line = address.line();
        postalCode = address.postalCode();
        city = address.city();
        province = address.province();
        country = address.country();
    }

    public void payWithin(int days, boolean fromEndOfMonth) {
        paymentDays = days;
        endOfMonth = fromEndOfMonth;
    }

    public void applyVat(@Nullable ServiceVat newVat) {
        vat = newVat;
    }

    public void replaceContacts(List<ClientContact> newContacts) {
        contacts.clear();
        contacts.addAll(newContacts);
    }

    public String getName() {
        return name;
    }

    public @Nullable String getVatId() {
        return vatId;
    }

    public @Nullable String getTaxCode() {
        return taxCode;
    }

    public @Nullable String getSdiCode() {
        return sdiCode;
    }

    public @Nullable String getPec() {
        return pec;
    }

    public @Nullable String getLine() {
        return line;
    }

    public @Nullable String getPostalCode() {
        return postalCode;
    }

    public @Nullable String getCity() {
        return city;
    }

    public @Nullable String getProvince() {
        return province;
    }

    public String getCountry() {
        return country;
    }

    public int getPaymentDays() {
        return paymentDays;
    }

    public boolean isEndOfMonth() {
        return endOfMonth;
    }

    public @Nullable ServiceVat getVat() {
        return vat;
    }

    public @Nullable String getNotes() {
        return notes;
    }

    public boolean isActive() {
        return active;
    }

    public List<ClientContact> getContacts() {
        return List.copyOf(contacts);
    }
}
