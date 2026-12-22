package it.orbita.marketing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Impostazioni del marketing dell'azienda. I promemoria dei carrelli partono solo se li attiva lei. */
@Entity
@Table(name = "marketing_settings")
public class MarketingSettings extends TenantScopedEntity {

    @Column(name = "newsletter_enabled", nullable = false)
    private boolean newsletterEnabled = true;

    @Column(name = "cart_recovery_enabled", nullable = false)
    private boolean cartRecoveryEnabled;

    /** Ore dall'ultima modifica del carrello al primo promemoria. */
    @Column(name = "first_reminder_hours", nullable = false)
    private int firstReminderHours = 4;

    /** Ore al secondo promemoria; nullo = se ne manda uno solo. */
    @Column(name = "second_reminder_hours")
    private @Nullable Integer secondReminderHours;

    /** Codice sconto offerto con il secondo promemoria. */
    @Column(name = "second_reminder_code", length = 50)
    private @Nullable String secondReminderCode;

    public void update(boolean newsletterEnabled, boolean cartRecoveryEnabled) {
        this.newsletterEnabled = newsletterEnabled;
        this.cartRecoveryEnabled = cartRecoveryEnabled;
    }

    public void planReminders(int firstHours, @Nullable Integer secondHours, @Nullable String code) {
        this.firstReminderHours = firstHours;
        this.secondReminderHours = secondHours;
        this.secondReminderCode = secondHours == null ? null : code;
    }

    public boolean isNewsletterEnabled() {
        return newsletterEnabled;
    }

    public boolean isCartRecoveryEnabled() {
        return cartRecoveryEnabled;
    }

    public int getFirstReminderHours() {
        return firstReminderHours;
    }

    public @Nullable Integer getSecondReminderHours() {
        return secondReminderHours;
    }

    public @Nullable String getSecondReminderCode() {
        return secondReminderCode;
    }
}
