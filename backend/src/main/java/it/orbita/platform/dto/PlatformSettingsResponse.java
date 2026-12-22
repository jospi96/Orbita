package it.orbita.platform.dto;

/** Canali di notifica attivi e regole di prenotazione predefinite. */
public record PlatformSettingsResponse(
        boolean emailEnabled,
        boolean telegramEnabled,
        boolean whatsappEnabled,
        boolean smsEnabled,
        int rejectionWindowMinutes,
        int minBookingNoticeMinutes,
        int minCancellationNoticeHours,
        int reconfirmationDaysBefore) {}
