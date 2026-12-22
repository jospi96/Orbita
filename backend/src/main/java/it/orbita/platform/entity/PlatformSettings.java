package it.orbita.platform.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.BaseEntity;

/** Parametri globali: una sola riga, creata dalla migrazione V7. */
@Entity
@Table(name = "platform_settings")
public class PlatformSettings extends BaseEntity {

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled;

    @Column(name = "telegram_enabled", nullable = false)
    private boolean telegramEnabled;

    @Column(name = "whatsapp_enabled", nullable = false)
    private boolean whatsappEnabled;

    @Column(name = "sms_enabled", nullable = false)
    private boolean smsEnabled;

    @Column(name = "rejection_window_minutes", nullable = false)
    private int rejectionWindowMinutes;

    @Column(name = "min_booking_notice_minutes", nullable = false)
    private int minBookingNoticeMinutes;

    @Column(name = "min_cancellation_notice_hours", nullable = false)
    private int minCancellationNoticeHours;

    @Column(name = "reconfirmation_days_before", nullable = false)
    private int reconfirmationDaysBefore;

    protected PlatformSettings() {}

    public void update(
            boolean email,
            boolean telegram,
            boolean whatsapp,
            boolean sms,
            int rejectionWindow,
            int minBookingNotice,
            int minCancellationNotice,
            int reconfirmationDays) {
        emailEnabled = email;
        telegramEnabled = telegram;
        whatsappEnabled = whatsapp;
        smsEnabled = sms;
        rejectionWindowMinutes = rejectionWindow;
        minBookingNoticeMinutes = minBookingNotice;
        minCancellationNoticeHours = minCancellationNotice;
        reconfirmationDaysBefore = reconfirmationDays;
    }

    public boolean isEmailEnabled() {
        return emailEnabled;
    }

    public boolean isTelegramEnabled() {
        return telegramEnabled;
    }

    public boolean isWhatsappEnabled() {
        return whatsappEnabled;
    }

    public boolean isSmsEnabled() {
        return smsEnabled;
    }

    public int getRejectionWindowMinutes() {
        return rejectionWindowMinutes;
    }

    public int getMinBookingNoticeMinutes() {
        return minBookingNoticeMinutes;
    }

    public int getMinCancellationNoticeHours() {
        return minCancellationNoticeHours;
    }

    public int getReconfirmationDaysBefore() {
        return reconfirmationDaysBefore;
    }
}
