package it.orbita.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;

/** Parametri globali. I valori di prenotazione valgono per i saloni che non hanno regole proprie. */
public record PlatformSettingsRequest(
        boolean emailEnabled,
        boolean telegramEnabled,
        boolean whatsappEnabled,
        boolean smsEnabled,
        @PositiveOrZero @Max(10_080) int rejectionWindowMinutes,
        @PositiveOrZero @Max(10_080) int minBookingNoticeMinutes,
        @PositiveOrZero @Max(720) int minCancellationNoticeHours,
        @PositiveOrZero @Max(30) int reconfirmationDaysBefore) {}
