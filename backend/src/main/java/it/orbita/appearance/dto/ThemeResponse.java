package it.orbita.appearance.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.appearance.model.UiTemplate;

/**
 * Tema da applicare. {@code inherited} vale true quando il salone non ha un tema proprio e usa
 * quello della piattaforma. {@code tenantActive} e' false per un salone sospeso.
 */
public record ThemeResponse(
        @Nullable UUID tenantId,
        @Nullable String tenantName,
        boolean tenantActive,
        boolean inherited,
        UiTemplate template,
        String primaryColor,
        String secondaryColor,
        String backgroundColor,
        String surfaceColor,
        String textColor,
        String fontFamily,
        int radiusPx,
        @Nullable UUID logoId,
        @Nullable UUID faviconId,
        @Nullable UUID coverId,
        @Nullable String logoUrl,
        @Nullable String faviconUrl,
        @Nullable String coverUrl) {}
