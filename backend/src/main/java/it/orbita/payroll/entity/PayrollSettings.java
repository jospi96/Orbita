package it.orbita.payroll.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Dati dell'azienda da scrivere sui cedolini e mese da cui sono ufficiali. */
@Entity
@Table(name = "payroll_settings")
public class PayrollSettings extends TenantScopedEntity {

    /** Primo mese ufficiale; nullo finche' i cedolini sono solo di prova. */
    @Column(name = "official_from")
    private @Nullable LocalDate officialFrom;

    @Column(name = "company_name", length = 200)
    private @Nullable String companyName;

    @Column(name = "company_tax_code", length = 30)
    private @Nullable String companyTaxCode;

    @Column(name = "company_address", length = 300)
    private @Nullable String companyAddress;

    /** Matricola INPS dell'azienda. */
    @Column(name = "inps_number", length = 50)
    private @Nullable String inpsNumber;

    /** Posizione assicurativa INAIL. */
    @Column(name = "inail_number", length = 50)
    private @Nullable String inailNumber;

    /** Autorizzazione INAIL alla stampa e numerazione del Libro unico. */
    @Column(name = "inail_authorization", length = 100)
    private @Nullable String inailAuthorization;

    public PayrollSettings() {}

    public record Company(
            @Nullable String name,
            @Nullable String taxCode,
            @Nullable String address,
            @Nullable String inpsNumber,
            @Nullable String inailNumber,
            @Nullable String inailAuthorization) {}

    public void update(@Nullable LocalDate official, Company company) {
        officialFrom = official == null ? null : official.withDayOfMonth(1);
        companyName = Strings.trimToNull(company.name());
        companyTaxCode = Strings.trimToNull(company.taxCode());
        companyAddress = Strings.trimToNull(company.address());
        inpsNumber = Strings.trimToNull(company.inpsNumber());
        inailNumber = Strings.trimToNull(company.inailNumber());
        inailAuthorization = Strings.trimToNull(company.inailAuthorization());
    }

    public boolean officialIn(LocalDate month) {
        return officialFrom != null && !month.isBefore(officialFrom);
    }

    public @Nullable LocalDate getOfficialFrom() {
        return officialFrom;
    }

    public Company company() {
        return new Company(companyName, companyTaxCode, companyAddress, inpsNumber, inailNumber, inailAuthorization);
    }
}
