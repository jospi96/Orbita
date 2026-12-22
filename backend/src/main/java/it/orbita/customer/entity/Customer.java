package it.orbita.customer.entity;

import java.time.Instant;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.customer.model.ContactChannel;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.PhoneNumbers;
import it.orbita.shared.util.Strings;

/**
 * Cliente finale del tenant. Puo' essere ospite o registrato (solo i registrati hanno
 * appuntamenti ricorrenti). Identificato da telefono + nome + cognome, unici nel tenant.
 */
@Entity
@Table(name = "customer")
public class Customer extends TenantScopedEntity {

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, length = 30)
    private String phone;

    /** Nome e cognome normalizzati: con tenant e telefono formano l'identità unica del cliente. */
    @Column(name = "match_key", nullable = false, length = 201)
    private String matchKey;

    @Column(length = 254)
    private String email;

    @Column(nullable = false)
    private boolean registered;

    @Column(name = "privacy_consent_at", nullable = false)
    private Instant privacyConsentAt;

    @Column(name = "marketing_consent", nullable = false)
    private boolean marketingConsent;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_channel", nullable = false, length = 20)
    private ContactChannel preferredChannel = ContactChannel.EMAIL;

    @Column(name = "telegram_chat_id", length = 50)
    private String telegramChatId;

    @Column(name = "no_show_count", nullable = false)
    private int noShowCount;

    @Column(name = "online_booking_blocked", nullable = false)
    private boolean onlineBookingBlocked;

    @Column(length = 2000)
    private String notes;

    protected Customer() {}

    public Customer(
            String firstName,
            String lastName,
            String phone,
            String email,
            boolean marketingConsent,
            Instant privacyConsentAt) {
        this.firstName = Strings.requireText(firstName, "Nome");
        this.lastName = Strings.requireText(lastName, "Cognome");
        this.phone = PhoneNumbers.normalize(phone);
        this.matchKey = matchKey(this.firstName, this.lastName);
        this.email = Strings.trimToNull(email);
        this.marketingConsent = marketingConsent;
        this.privacyConsentAt = privacyConsentAt;
    }

    /** Chiave di confronto per nome e cognome: spazi esterni e maiuscole non contano. */
    public static String matchKey(String firstName, String lastName) {
        return (firstName.strip() + "|" + lastName.strip()).toLowerCase(Locale.ROOT);
    }

    /**
     * Aggiunge i dati lasciati in una nuova prenotazione. Il consenso si aggiunge soltanto: una casella
     * non spuntata non e' una revoca.
     *
     * @param replaceEmail vero se un'email diversa prende il posto di quella presente
     * @return vero se qualcosa e' cambiato
     */
    public boolean complete(@Nullable String newEmail, boolean consent, boolean replaceEmail) {
        String given = Strings.trimToNull(newEmail);
        boolean emailChanges = given != null && !given.equals(email) && (email == null || replaceEmail);
        boolean consentChanges = consent && !marketingConsent;
        if (emailChanges) {
            email = given;
        }
        marketingConsent = marketingConsent || consent;
        return emailChanges || consentChanges;
    }

    /** Registra un no-show; alla soglia blocca la prenotazione online (lo staff puo' ancora prenotare). */
    public void recordNoShow(int blockThreshold) {
        noShowCount++;
        if (noShowCount >= blockThreshold) {
            onlineBookingBlocked = true;
        }
    }

    public void unblockOnlineBooking() {
        onlineBookingBlocked = false;
        noShowCount = 0;
    }

    public void register() {
        registered = true;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public boolean isRegistered() {
        return registered;
    }

    public Instant getPrivacyConsentAt() {
        return privacyConsentAt;
    }

    public boolean isMarketingConsent() {
        return marketingConsent;
    }

    public ContactChannel getPreferredChannel() {
        return preferredChannel;
    }

    public String getTelegramChatId() {
        return telegramChatId;
    }

    public int getNoShowCount() {
        return noShowCount;
    }

    public boolean isOnlineBookingBlocked() {
        return onlineBookingBlocked;
    }

    public String getNotes() {
        return notes;
    }
}
