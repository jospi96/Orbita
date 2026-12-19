package it.crm.customer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.crm.shared.tenancy.TenantScopedEntity;

/**
 * Cliente finale del tenant. Puo' essere ospite o registrato (solo i registrati hanno
 * appuntamenti ricorrenti). Identificato da telefono + nome + cognome.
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

    protected Customer() {
    }

    public Customer(String firstName, String lastName, String phone, String email, boolean marketingConsent) {
        this.firstName = firstName.trim();
        this.lastName = lastName.trim();
        this.phone = PhoneNumbers.normalize(phone);
        this.email = email;
        this.marketingConsent = marketingConsent;
        this.privacyConsentAt = Instant.now();
    }

    /** Registra un no-show; oltre la soglia blocca la prenotazione online (lo staff puo' ancora prenotare). */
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

    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public boolean isRegistered() { return registered; }
    public boolean isMarketingConsent() { return marketingConsent; }
    public ContactChannel getPreferredChannel() { return preferredChannel; }
    public String getTelegramChatId() { return telegramChatId; }
    public int getNoShowCount() { return noShowCount; }
    public boolean isOnlineBookingBlocked() { return onlineBookingBlocked; }
    public String getNotes() { return notes; }
}
