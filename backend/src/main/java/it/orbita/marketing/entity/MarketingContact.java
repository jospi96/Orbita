package it.orbita.marketing.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.marketing.model.ContactSource;
import it.orbita.marketing.model.NewsletterStatus;
import it.orbita.shared.entity.TenantScopedEntity;

/**
 * Persona a cui un'insegna puo' scrivere. Tiene le date di richiesta, conferma e disiscrizione, che
 * sono la prova del consenso, e il segreto del link con cui gestisce le sue preferenze.
 */
@Entity
@Table(name = "marketing_contact")
public class MarketingContact extends TenantScopedEntity {

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(nullable = false, length = 254, updatable = false)
    private String email;

    @Column(name = "first_name", length = 100)
    private @Nullable String firstName;

    @Column(nullable = false, length = 2)
    private String language;

    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NewsletterStatus newsletter = NewsletterStatus.NONE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContactSource source;

    @Column(name = "requested_at")
    private @Nullable Instant requestedAt;

    @Column(name = "confirmed_at")
    private @Nullable Instant confirmedAt;

    @Column(name = "unsubscribed_at")
    private @Nullable Instant unsubscribedAt;

    @Column(name = "cart_reminders_stopped", nullable = false)
    private boolean cartRemindersStopped;

    protected MarketingContact() {}

    public MarketingContact(UUID storefrontId, String email, String language, String token, ContactSource source) {
        this.storefrontId = storefrontId;
        this.email = email;
        this.language = language;
        this.token = token;
        this.source = source;
    }

    /** Chiede l'iscrizione, che vale solo dopo la conferma dal link. */
    public void request(@Nullable String firstName, String language, ContactSource source, Instant now) {
        if (firstName != null) {
            this.firstName = firstName;
        }
        this.language = language;
        this.source = source;
        this.newsletter = NewsletterStatus.PENDING;
        this.requestedAt = now;
    }

    /** Il link arriva solo alla casella del contatto: aprirlo prova che l'indirizzo e' suo. */
    public void subscribe(Instant now) {
        if (newsletter == NewsletterStatus.SUBSCRIBED) {
            return;
        }
        this.newsletter = NewsletterStatus.SUBSCRIBED;
        this.confirmedAt = now;
        this.unsubscribedAt = null;
        if (requestedAt == null) {
            this.requestedAt = now;
        }
    }

    public void unsubscribe(Instant now) {
        if (newsletter == NewsletterStatus.PENDING || newsletter == NewsletterStatus.SUBSCRIBED) {
            this.newsletter = NewsletterStatus.UNSUBSCRIBED;
            this.unsubscribedAt = now;
        }
    }

    public void nameIfMissing(@Nullable String name) {
        if (firstName == null) {
            this.firstName = name;
        }
    }

    public void stopCartReminders(boolean stop) {
        this.cartRemindersStopped = stop;
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public String getEmail() {
        return email;
    }

    public @Nullable String getFirstName() {
        return firstName;
    }

    public String getLanguage() {
        return language;
    }

    public String getToken() {
        return token;
    }

    public NewsletterStatus getNewsletter() {
        return newsletter;
    }

    public ContactSource getSource() {
        return source;
    }

    public @Nullable Instant getRequestedAt() {
        return requestedAt;
    }

    public @Nullable Instant getConfirmedAt() {
        return confirmedAt;
    }

    public @Nullable Instant getUnsubscribedAt() {
        return unsubscribedAt;
    }

    public boolean isCartRemindersStopped() {
        return cartRemindersStopped;
    }
}
