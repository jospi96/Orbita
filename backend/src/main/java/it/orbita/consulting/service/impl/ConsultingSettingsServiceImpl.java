package it.orbita.consulting.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ConsultingSettingsRepository;
import it.orbita.consulting.dto.ConsultantOption;
import it.orbita.consulting.dto.ConsultingSettingsDto;
import it.orbita.consulting.entity.ConsultingSettings;
import it.orbita.consulting.service.ConsultingSettingsService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.service.EmployeeService;

@Service
@Transactional(readOnly = true)
class ConsultingSettingsServiceImpl implements ConsultingSettingsService {

    private final ConsultingSettingsRepository settings;
    private final EmployeeService employees;
    private final ActivityLog activities;

    ConsultingSettingsServiceImpl(
            ConsultingSettingsRepository settings, EmployeeService employees, ActivityLog activities) {
        this.settings = settings;
        this.employees = employees;
        this.activities = activities;
    }

    @Override
    public ConsultingSettingsDto get() {
        return toDto(current());
    }

    @Override
    @Transactional
    public ConsultingSettingsDto update(ConsultingSettingsDto request) {
        ConsultingSettings current = current();
        current.update(
                request.offerValidDays(),
                Strings.trimToNull(request.letterhead()),
                Strings.trimToNull(request.offerTerms()),
                Strings.trimToNull(request.notificationEmail()));
        activities.record("CONSULTING_SETTINGS_CHANGED", "Impostazioni della consulenza modificate");
        return toDto(settings.save(current));
    }

    @Override
    public List<ConsultantOption> consultants() {
        return employees.directory().stream()
                .map(e -> new ConsultantOption(e.id(), e.name(), e.jobTitle(), e.skills(), e.active()))
                .toList();
    }

    ConsultingSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(ConsultingSettings::new);
    }

    private static ConsultingSettingsDto toDto(ConsultingSettings s) {
        return new ConsultingSettingsDto(
                s.getOfferValidDays(), s.getLetterhead(), s.getOfferTerms(), s.getNotificationEmail());
    }
}
