package it.orbita.workforce.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.model.EmployeeKind;

/** Persona che lavora per l'azienda, dipendente o esterna. Lo stipendio sta nei contratti, con un altro permesso. */
@Entity
@Table(name = "workforce_employee")
public class Employee extends TenantScopedEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmployeeKind kind;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 254)
    private @Nullable String email;

    @Column(length = 30)
    private @Nullable String phone;

    @Column(name = "tax_code", length = 16)
    private @Nullable String taxCode;

    /** Solo per gli esterni. */
    @Column(name = "vat_number", length = 30)
    private @Nullable String vatNumber;

    @Column(name = "job_title", length = 150)
    private @Nullable String jobTitle;

    @Column(length = 1000)
    private @Nullable String skills;

    /** Chi approva ore, assenze e richieste. */
    @Column(name = "manager_id")
    private @Nullable UUID managerId;

    /** Account con cui la persona entra in Orbita. */
    @Column(name = "user_id")
    private @Nullable UUID userId;

    @Column(length = 2000)
    private @Nullable String notes;

    @Column(nullable = false)
    private boolean active = true;

    protected Employee() {}

    public Employee(EmployeeKind kind, String firstName, String lastName) {
        this.kind = kind;
        rename(firstName, lastName);
    }

    /** Dati facoltativi della scheda. */
    public record Details(
            @Nullable String email,
            @Nullable String phone,
            @Nullable String taxCode,
            @Nullable String vatNumber,
            @Nullable String jobTitle,
            @Nullable String skills,
            @Nullable String notes) {}

    public void rename(String newFirstName, String newLastName) {
        firstName = Strings.requireText(newFirstName, "Nome");
        lastName = Strings.requireText(newLastName, "Cognome");
    }

    public void update(EmployeeKind newKind, Details details, boolean newActive) {
        kind = newKind;
        email = Strings.trimToNull(details.email());
        phone = Strings.trimToNull(details.phone());
        taxCode = Strings.trimToNull(details.taxCode());
        vatNumber = newKind == EmployeeKind.EXTERNAL ? Strings.trimToNull(details.vatNumber()) : null;
        jobTitle = Strings.trimToNull(details.jobTitle());
        skills = Strings.trimToNull(details.skills());
        notes = Strings.trimToNull(details.notes());
        active = newActive;
    }

    public void reportTo(@Nullable UUID newManagerId) {
        managerId = newManagerId;
    }

    public void linkAccount(@Nullable UUID newUserId) {
        userId = newUserId;
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    public EmployeeKind getKind() {
        return kind;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public @Nullable String getEmail() {
        return email;
    }

    public @Nullable String getPhone() {
        return phone;
    }

    public @Nullable String getTaxCode() {
        return taxCode;
    }

    public @Nullable String getVatNumber() {
        return vatNumber;
    }

    public @Nullable String getJobTitle() {
        return jobTitle;
    }

    public @Nullable String getSkills() {
        return skills;
    }

    public @Nullable UUID getManagerId() {
        return managerId;
    }

    public @Nullable UUID getUserId() {
        return userId;
    }

    public @Nullable String getNotes() {
        return notes;
    }

    public boolean isActive() {
        return active;
    }
}
