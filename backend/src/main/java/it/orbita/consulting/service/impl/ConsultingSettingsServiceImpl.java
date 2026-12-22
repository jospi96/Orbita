package it.orbita.consulting.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ConsultingSettingsRepository;
import it.orbita.consulting.dao.InternalActivityRepository;
import it.orbita.consulting.dto.ActivityDto;
import it.orbita.consulting.dto.ConsultantOption;
import it.orbita.consulting.dto.ConsultingSettingsDto;
import it.orbita.consulting.entity.ConsultingSettings;
import it.orbita.consulting.entity.InternalActivity;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.service.ConsultingSettingsService;
import it.orbita.consulting.util.ServiceVats;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.service.EmployeeService;

@Service
@Transactional(readOnly = true)
class ConsultingSettingsServiceImpl implements ConsultingSettingsService {

    private final ConsultingSettingsRepository settings;
    private final InternalActivityRepository internalActivities;
    private final EmployeeService employees;
    private final ActivityLog activities;

    ConsultingSettingsServiceImpl(
            ConsultingSettingsRepository settings,
            InternalActivityRepository internalActivities,
            EmployeeService employees,
            ActivityLog activities) {
        this.settings = settings;
        this.internalActivities = internalActivities;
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
        current.updateHours(request.hoursPerDay(), request.budgetAlertPercent());
        current.applyVat(ServiceVats.checked(request.vat()));
        activities.record("CONSULTING_SETTINGS_CHANGED", "Impostazioni della consulenza modificate");
        return toDto(settings.save(current));
    }

    @Override
    public List<ConsultantOption> consultants() {
        return employees.directory().stream()
                .map(e -> new ConsultantOption(e.id(), e.name(), e.jobTitle(), e.skills(), e.active()))
                .toList();
    }

    @Override
    public List<ActivityDto> activities() {
        return internalActivities.findAllByOrderByName().stream()
                .map(a -> new ActivityDto(a.getId(), a.getName(), a.isActive()))
                .toList();
    }

    @Override
    @Transactional
    public List<ActivityDto> updateActivities(List<ActivityDto> request) {
        Map<UUID, InternalActivity> known = internalActivities.findAll().stream()
                .collect(Collectors.toMap(InternalActivity::getId, Function.identity()));
        for (ActivityDto dto : request) {
            InternalActivity activity = dto.id() == null ? new InternalActivity(dto.name()) : known.get(dto.id());
            if (activity == null) {
                throw new ResourceNotFoundException("Attivita'", dto.id());
            }
            activity.update(dto.name(), dto.active());
            known.put(activity.getId() == null ? UUID.randomUUID() : activity.getId(), activity);
        }
        Set<String> names = new HashSet<>();
        known.values().forEach(activity -> {
            if (!names.add(activity.getName().toLowerCase(Locale.ITALIAN))) {
                throw new BusinessRuleException(
                        ConsultingErrorCode.DUPLICATE_ACTIVITY,
                        "C'e' gia' un'attivita' \"" + activity.getName() + "\"");
            }
        });
        internalActivities.saveAllAndFlush(known.values());
        activities.record("CONSULTING_SETTINGS_CHANGED", "Attivita' interne modificate");
        return activities();
    }

    ConsultingSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(ConsultingSettings::new);
    }

    private static ConsultingSettingsDto toDto(ConsultingSettings s) {
        return new ConsultingSettingsDto(
                s.getOfferValidDays(),
                s.getLetterhead(),
                s.getOfferTerms(),
                s.getNotificationEmail(),
                s.getHoursPerDay(),
                s.getBudgetAlertPercent(),
                ServiceVats.toDto(s.getVat()));
    }
}
