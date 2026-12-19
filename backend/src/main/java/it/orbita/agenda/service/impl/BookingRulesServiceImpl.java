package it.orbita.agenda.service.impl;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.BookingRulesRepository;
import it.orbita.agenda.entity.BookingRules;
import it.orbita.agenda.service.BookingRulesService;
import it.orbita.platform.dto.PlatformSettingsResponse;
import it.orbita.platform.service.PlatformSettingsService;

/** Regole di prenotazione del salone; se mancano usa i parametri globali della piattaforma. */
@Service
@Transactional(readOnly = true)
class BookingRulesServiceImpl implements BookingRulesService {

    private final BookingRulesRepository rules;
    private final PlatformSettingsService platformSettings;

    BookingRulesServiceImpl(BookingRulesRepository rules, PlatformSettingsService platformSettings) {
        this.rules = rules;
        this.platformSettings = platformSettings;
    }

    @Override
    public BookingRules forLocation(UUID locationId) {
        return rules.findByLocationId(locationId)
                .or(rules::findByLocationIdIsNull)
                .orElseGet(() -> {
                    PlatformSettingsResponse defaults = platformSettings.get();
                    return BookingRules.platformDefaults(
                            defaults.rejectionWindowMinutes(),
                            defaults.minBookingNoticeMinutes(),
                            defaults.minCancellationNoticeHours(),
                            defaults.reconfirmationDaysBefore());
                });
    }
}
