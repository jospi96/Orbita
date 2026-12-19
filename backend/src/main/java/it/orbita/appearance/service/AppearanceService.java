package it.orbita.appearance.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.appearance.dto.TemplateResponse;
import it.orbita.appearance.dto.ThemeRequest;
import it.orbita.appearance.dto.ThemeResponse;
import it.orbita.appearance.model.UiTemplate;

/** Tema e template della piattaforma e dei saloni. */
public interface AppearanceService {

    /** Tema da applicare: quello del salone, o della piattaforma se il salone non ne ha uno. */
    ThemeResponse effective(@Nullable UUID tenantId);

    ThemeResponse platform();

    ThemeResponse updatePlatform(ThemeRequest request);

    ThemeResponse updateTenant(UUID tenantId, ThemeRequest request);

    /** Il salone torna a usare il tema della piattaforma. */
    ThemeResponse resetTenant(UUID tenantId);

    /** Tema iniziale di un salone nuovo: quello della piattaforma con il template del suo settore. */
    void createForNewTenant(UUID tenantId, UiTemplate template);

    List<TemplateResponse> templates();
}
