package it.orbita.identity.entity;

import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.BaseEntity;
import it.orbita.shared.util.Strings;

/**
 * Account di accesso dello staff. E' globale (non tenant-scoped): la stessa persona puo'
 * appartenere a piu' tenant tramite {@link Membership}.
 */
@Entity
@Table(name = "user_account")
public class UserAccount extends BaseEntity {

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "display_name", nullable = false, length = 200)
    private String displayName;

    @Column(name = "password_hash", length = 200)
    private String passwordHash;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "super_admin", nullable = false)
    private boolean superAdmin;

    protected UserAccount() {}

    public UserAccount(String email, String displayName) {
        this.email = Strings.requireText(email, "Email").toLowerCase(Locale.ROOT);
        this.displayName = Strings.requireText(displayName, "Nome visualizzato");
    }

    /** Imposta la password, gia' trasformata in hash dal {@code PasswordEncoder}. */
    public void changePassword(String passwordHash) {
        this.passwordHash = Strings.requireText(passwordHash, "Password");
    }

    /** Dati anagrafici e di accesso; il telefono e' facoltativo. */
    public void updateDetails(String newEmail, String newDisplayName, String newPhone) {
        email = Strings.requireText(newEmail, "Email").toLowerCase(Locale.ROOT);
        displayName = Strings.requireText(newDisplayName, "Nome visualizzato");
        phone = Strings.trimToNull(newPhone);
    }

    public void grantSuperAdmin() {
        superAdmin = true;
    }

    public void deactivate() {
        active = false;
    }

    public void activate() {
        active = true;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isSuperAdmin() {
        return superAdmin;
    }
}
