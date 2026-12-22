package it.orbita.platform.service.impl;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.platform.dao.PlatformSettingsRepository;
import it.orbita.platform.dto.PlatformSettingsRequest;
import it.orbita.platform.dto.PlatformSettingsResponse;
import it.orbita.platform.entity.PlatformSettings;
import it.orbita.platform.service.PlatformSettingsService;
import it.orbita.shared.activity.ActivityRecorded;

/** Lettura e modifica dei parametri globali della piattaforma. */
@Service
@Transactional(readOnly = true)
class PlatformSettingsServiceImpl implements PlatformSettingsService {

    private final PlatformSettingsRepository settings;
    private final ApplicationEventPublisher events;

    PlatformSettingsServiceImpl(PlatformSettingsRepository settings, ApplicationEventPublisher events) {
        this.settings = settings;
        this.events = events;
    }

    @Override
    public PlatformSettingsResponse get() {
        return toResponse(current());
    }

    @Override
    @Transactional
    public PlatformSettingsResponse update(PlatformSettingsRequest request) {
        PlatformSettings current = current();
        current.update(
                request.emailEnabled(),
                request.telegramEnabled(),
                request.whatsappEnabled(),
                request.smsEnabled(),
                request.rejectionWindowMinutes(),
                request.minBookingNoticeMinutes(),
                request.minCancellationNoticeHours(),
                request.reconfirmationDaysBefore());
        events.publishEvent(new ActivityRecorded("SETTINGS_CHANGED", "Parametri globali modificati", null));
        return toResponse(current);
    }

    private PlatformSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc()
                .orElseThrow(() -> new IllegalStateException("Mancano i parametri della piattaforma (migrazione V7)"));
    }

    private static PlatformSettingsResponse toResponse(PlatformSettings s) {
        return new PlatformSettingsResponse(
                s.isEmailEnabled(),
                s.isTelegramEnabled(),
                s.isWhatsappEnabled(),
                s.isSmsEnabled(),
                s.getRejectionWindowMinutes(),
                s.getMinBookingNoticeMinutes(),
                s.getMinCancellationNoticeHours(),
                s.getReconfirmationDaysBefore());
    }
}
