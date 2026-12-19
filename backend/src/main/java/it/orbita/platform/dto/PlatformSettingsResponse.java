package it.orbita.platform.dto;

public record PlatformSettingsResponse(
        boolean emailEnabled,
        boolean telegramEnabled,
        boolean whatsappEnabled,
        int rejectionWindowMinutes,
        int minBookingNoticeMinutes,
        int minCancellationNoticeHours,
        int reconfirmationDaysBefore) {}
