package it.orbita.helpdesk.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.helpdesk.dao.SupportSettingsRepository;
import it.orbita.helpdesk.dto.SupportSettingsRequest;
import it.orbita.helpdesk.dto.SupportSettingsResponse;
import it.orbita.helpdesk.entity.SupportSettings;
import it.orbita.helpdesk.service.SupportSettingsService;
import it.orbita.identity.service.UserService;
import it.orbita.shared.util.Strings;

/** Senza un indirizzo scelto le domande arrivano agli amministratori dell'azienda. */
@Service
@Transactional(readOnly = true)
class SupportSettingsServiceImpl implements SupportSettingsService {

    private final SupportSettingsRepository settings;
    private final UserService users;

    SupportSettingsServiceImpl(SupportSettingsRepository settings, UserService users) {
        this.settings = settings;
        this.users = users;
    }

    @Override
    public SupportSettingsResponse get() {
        return toResponse(current());
    }

    @Override
    @Transactional
    public SupportSettingsResponse update(SupportSettingsRequest request) {
        SupportSettings current = current();
        current.sendTo(Strings.trimToNull(request.staffEmail()));
        return toResponse(settings.save(current));
    }

    private SupportSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(SupportSettings::new);
    }

    private SupportSettingsResponse toResponse(SupportSettings current) {
        String chosen = current.getStaffEmail();
        return new SupportSettingsResponse(chosen, chosen == null ? users.adminEmails() : List.of(chosen));
    }
}
