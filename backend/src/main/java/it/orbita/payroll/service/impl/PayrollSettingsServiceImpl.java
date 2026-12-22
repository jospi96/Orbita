package it.orbita.payroll.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.PayrollSettingsRepository;
import it.orbita.payroll.dto.PayrollSettingsDto;
import it.orbita.payroll.entity.PayrollSettings;
import it.orbita.payroll.exception.PayrollErrorCode;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.service.TenantService;

/** Dati dell'azienda per i cedolini. */
@Service
@Transactional(readOnly = true)
class PayrollSettingsServiceImpl {

    private final PayrollSettingsRepository settings;
    private final TenantService tenants;
    private final ActivityLog activities;

    PayrollSettingsServiceImpl(PayrollSettingsRepository settings, TenantService tenants, ActivityLog activities) {
        this.settings = settings;
        this.tenants = tenants;
        this.activities = activities;
    }

    PayrollSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(PayrollSettings::new);
    }

    /** Dati da stampare; senza ragione sociale vale il nome dell'azienda in Orbita. */
    PayrollSettings.Company company() {
        PayrollSettings.Company own = current().company();
        return own.name() != null
                ? own
                : new PayrollSettings.Company(
                        tenants.get(TenantContext.require()).name(),
                        own.taxCode(),
                        own.address(),
                        own.inpsNumber(),
                        own.inailNumber(),
                        own.inailAuthorization());
    }

    PayrollSettingsDto read() {
        PayrollSettings found = current();
        PayrollSettings.Company own = found.company();
        return new PayrollSettingsDto(
                found.getOfficialFrom(),
                own.name(),
                own.taxCode(),
                own.address(),
                own.inpsNumber(),
                own.inailNumber(),
                own.inailAuthorization());
    }

    @Transactional
    PayrollSettingsDto update(PayrollSettingsDto request) {
        if (request.officialFrom() != null && (request.companyName() == null || request.companyTaxCode() == null)) {
            throw new BusinessRuleException(
                    PayrollErrorCode.INVALID_RULES,
                    "Per i cedolini ufficiali servono almeno la ragione sociale e il codice fiscale dell'azienda");
        }
        PayrollSettings target = current();
        target.update(
                request.officialFrom(),
                new PayrollSettings.Company(
                        request.companyName(),
                        request.companyTaxCode(),
                        request.companyAddress(),
                        request.inpsNumber(),
                        request.inailNumber(),
                        request.inailAuthorization()));
        settings.save(target);
        activities.record("PAYROLL_SETTINGS_CHANGED", "Dati dell'azienda per i cedolini modificati");
        return read();
    }
}
