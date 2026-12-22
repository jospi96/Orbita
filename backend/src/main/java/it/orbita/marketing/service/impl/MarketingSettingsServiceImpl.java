package it.orbita.marketing.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.service.DiscountAdminService;
import it.orbita.marketing.dao.MarketingSettingsRepository;
import it.orbita.marketing.dto.MarketingSettingsDto;
import it.orbita.marketing.entity.MarketingSettings;
import it.orbita.marketing.exception.MarketingErrorCode;
import it.orbita.marketing.service.MarketingSettingsService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.Strings;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

@Service
@Transactional(readOnly = true)
class MarketingSettingsServiceImpl implements MarketingSettingsService {

    private final MarketingSettingsRepository settings;
    private final DiscountAdminService discounts;
    private final TenantService tenants;
    private final ActivityLog activities;

    MarketingSettingsServiceImpl(
            MarketingSettingsRepository settings,
            DiscountAdminService discounts,
            TenantService tenants,
            ActivityLog activities) {
        this.settings = settings;
        this.discounts = discounts;
        this.tenants = tenants;
        this.activities = activities;
    }

    @Override
    public MarketingSettingsDto get() {
        return toDto(current());
    }

    @Override
    @Transactional
    public MarketingSettingsDto update(MarketingSettingsDto request) {
        Integer second = request.secondReminderHours();
        if (second != null && second <= request.firstReminderHours()) {
            throw new BusinessRuleException(
                    MarketingErrorCode.INVALID_SETTINGS, "Il secondo promemoria deve partire dopo il primo");
        }
        String code = Strings.trimToNull(request.secondReminderCode());
        if (second != null && code != null) {
            requireCode(code);
        }
        MarketingSettings current = current();
        current.update(request.newsletterEnabled(), request.cartRecoveryEnabled());
        current.planReminders(request.firstReminderHours(), second, code);
        activities.record("MARKETING_SETTINGS_CHANGED", "Impostazioni di newsletter e carrelli modificate");
        return toDto(settings.save(current));
    }

    private void requireCode(String code) {
        boolean usable = discounts.codes().stream()
                .anyMatch(known -> known.active() && known.code().equalsIgnoreCase(code));
        if (!usable) {
            throw new BusinessRuleException(
                    MarketingErrorCode.INVALID_SETTINGS, "Non c'e' un codice sconto attivo \"" + code + "\"");
        }
    }

    MarketingSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(MarketingSettings::new);
    }

    /** Vero se il super admin ha attivato il modulo per l'azienda corrente. */
    boolean moduleActive() {
        return tenants.get(TenantContext.require()).modules().contains(ModuleCode.MARKETING);
    }

    private static MarketingSettingsDto toDto(MarketingSettings settings) {
        return new MarketingSettingsDto(
                settings.isNewsletterEnabled(),
                settings.isCartRecoveryEnabled(),
                settings.getFirstReminderHours(),
                settings.getSecondReminderHours(),
                settings.getSecondReminderCode());
    }
}
