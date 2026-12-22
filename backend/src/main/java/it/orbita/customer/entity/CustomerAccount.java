package it.orbita.customer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/**
 * Account di un cliente dell'azienda, lo stesso nel negozio online e nel salone, senza alcun permesso
 * sul back office. Si entra con la password, con Google o con tutti e due. Quello che il cliente ha
 * fatto da ospite si collega solo a un'email verificata.
 */
@Entity
@Table(name = "shop_account")
public class CustomerAccount extends TenantScopedEntity {

    @Column(nullable = false, length = 200, updatable = false)
    private String email;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 50)
    private @Nullable String phone;

    @Column(name = "password_hash", length = 200)
    private @Nullable String passwordHash;

    @Column(name = "google_subject", length = 100)
    private @Nullable String googleSubject;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    protected CustomerAccount() {}

    public CustomerAccount(String email, String firstName, String lastName, @Nullable String phone) {
        this.email = email;
        updateProfile(firstName, lastName, phone);
    }

    public final void updateProfile(String firstName, String lastName, @Nullable String phone) {
        this.firstName = Strings.requireText(firstName, "Nome");
        this.lastName = Strings.requireText(lastName, "Cognome");
        this.phone = phone;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /**
     * Collega l'accesso con Google, che garantisce l'email. Se l'email non era ancora verificata la
     * password si toglie: potrebbe averla scelta qualcun altro.
     */
    public void linkGoogle(String subject) {
        if (!emailVerified) {
            this.passwordHash = null;
        }
        this.googleSubject = subject;
        this.emailVerified = true;
    }

    public void verifyEmail() {
        this.emailVerified = true;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public @Nullable String getPhone() {
        return phone;
    }

    public @Nullable String getPasswordHash() {
        return passwordHash;
    }

    public @Nullable String getGoogleSubject() {
        return googleSubject;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }
}
