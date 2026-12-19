package it.orbita.appearance.service.impl;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.appearance.dao.MediaAssetRepository;
import it.orbita.appearance.dao.ThemeSettingsRepository;
import it.orbita.appearance.dto.TemplateResponse;
import it.orbita.appearance.dto.ThemeRequest;
import it.orbita.appearance.dto.ThemeResponse;
import it.orbita.appearance.entity.MediaAsset;
import it.orbita.appearance.entity.ThemeSettings;
import it.orbita.appearance.exception.AppearanceErrorCode;
import it.orbita.appearance.model.MediaKind;
import it.orbita.appearance.model.UiTemplate;
import it.orbita.appearance.service.AppearanceService;
import it.orbita.shared.activity.ActivityRecorded;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

/** Tema in uso, modifica del tema della piattaforma o del salone e ritorno a quello ereditato. */
@Service
@Transactional(readOnly = true)
class AppearanceServiceImpl implements AppearanceService {

    private final ThemeSettingsRepository themes;
    private final MediaAssetRepository assets;
    private final TenantService tenants;
    private final ApplicationEventPublisher events;

    AppearanceServiceImpl(
            ThemeSettingsRepository themes,
            MediaAssetRepository assets,
            TenantService tenants,
            ApplicationEventPublisher events) {
        this.themes = themes;
        this.assets = assets;
        this.tenants = tenants;
        this.events = events;
    }

    @Override
    public ThemeResponse effective(@Nullable UUID tenantId) {
        if (tenantId == null) {
            return toResponse(platformTheme(), null, false);
        }
        TenantResponse tenant = tenants.get(tenantId);
        return themes.findByTenantId(tenantId)
                .map(theme -> toResponse(theme, tenant, false))
                .orElseGet(() -> toResponse(platformTheme(), tenant, true));
    }

    @Override
    public ThemeResponse platform() {
        return effective(null);
    }

    @Override
    @Transactional
    public ThemeResponse updatePlatform(ThemeRequest request) {
        ThemeSettings theme = platformTheme();
        theme.apply(values(request, null));
        events.publishEvent(new ActivityRecorded("THEME_CHANGED", "Tema della piattaforma modificato", null));
        return toResponse(theme, null, false);
    }

    @Override
    @Transactional
    public ThemeResponse updateTenant(UUID tenantId, ThemeRequest request) {
        TenantResponse tenant = tenants.get(tenantId);
        ThemeSettings theme = themes.findByTenantId(tenantId)
                .orElseGet(() -> themes.save(ThemeSettings.copyFor(tenantId, platformTheme())));
        theme.apply(values(request, tenantId));
        events.publishEvent(
                new ActivityRecorded("THEME_CHANGED", "Tema di " + tenant.name() + " modificato", tenantId));
        return toResponse(theme, tenant, false);
    }

    @Override
    @Transactional
    public ThemeResponse resetTenant(UUID tenantId) {
        TenantResponse tenant = tenants.get(tenantId);
        themes.findByTenantId(tenantId).ifPresent(themes::delete);
        events.publishEvent(new ActivityRecorded(
                "THEME_RESET", tenant.name() + " usa di nuovo il tema della piattaforma", tenantId));
        return toResponse(platformTheme(), tenant, true);
    }

    @Override
    @Transactional
    public void createForNewTenant(UUID tenantId, UiTemplate template) {
        if (themes.findByTenantId(tenantId).isPresent()) {
            return;
        }
        ThemeSettings platform = platformTheme();
        if (platform.getTemplate() == template) {
            return;
        }
        ThemeSettings theme = ThemeSettings.copyFor(tenantId, platform);
        theme.changeTemplate(template);
        themes.save(theme);
    }

    @Override
    public List<TemplateResponse> templates() {
        return Arrays.stream(UiTemplate.values())
                .map(template -> new TemplateResponse(template, template.displayName(), template.description()))
                .toList();
    }

    private ThemeSettings platformTheme() {
        return themes.findByTenantIdIsNull()
                .orElseThrow(() -> new IllegalStateException("Manca il tema della piattaforma (migrazione V7)"));
    }

    /** Le immagini indicate devono esistere, essere del tipo giusto e della piattaforma o del salone. */
    private ThemeSettings.ThemeValues values(ThemeRequest request, @Nullable UUID tenantId) {
        return new ThemeSettings.ThemeValues(
                request.template(),
                request.primaryColor(),
                request.secondaryColor(),
                request.backgroundColor(),
                request.surfaceColor(),
                request.textColor(),
                request.fontFamily(),
                request.radiusPx(),
                checkImage(request.logoId(), MediaKind.LOGO, tenantId),
                checkImage(request.faviconId(), MediaKind.FAVICON, tenantId),
                checkImage(request.coverId(), MediaKind.COVER, tenantId));
    }

    private @Nullable UUID checkImage(@Nullable UUID id, MediaKind kind, @Nullable UUID tenantId) {
        if (id == null) {
            return null;
        }
        MediaAsset asset = assets.findById(id).orElseThrow(() -> new ResourceNotFoundException("Immagine", id));
        boolean ownedHere = asset.getTenantId() == null || asset.getTenantId().equals(tenantId);
        if (asset.getKind() != kind || !ownedHere) {
            throw new BusinessRuleException(
                    AppearanceErrorCode.WRONG_IMAGE_KIND, "L'immagine scelta non puo' essere usata come " + kind);
        }
        return id;
    }

    private static ThemeResponse toResponse(ThemeSettings theme, @Nullable TenantResponse tenant, boolean inherited) {
        return new ThemeResponse(
                tenant == null ? null : tenant.id(),
                tenant == null ? null : tenant.name(),
                tenant == null || tenant.active(),
                inherited,
                theme.getTemplate(),
                theme.getPrimaryColor(),
                theme.getSecondaryColor(),
                theme.getBackgroundColor(),
                theme.getSurfaceColor(),
                theme.getTextColor(),
                theme.getFontFamily(),
                theme.getRadiusPx(),
                theme.getLogoId(),
                theme.getFaviconId(),
                theme.getCoverId(),
                url(theme.getLogoId()),
                url(theme.getFaviconId()),
                url(theme.getCoverId()));
    }

    private static @Nullable String url(@Nullable UUID id) {
        return id == null ? null : MediaServiceImpl.url(id);
    }
}
