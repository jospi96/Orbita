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

    /** Tema della piattaforma, predefinito per tutti i saloni. */
    ThemeResponse platform();

    /** Modifica il tema della piattaforma; i saloni che lo ereditano cambiano subito. */
    ThemeResponse updatePlatform(ThemeRequest request);

    /** Salva un tema proprio del salone, che smette di ereditare quello della piattaforma. */
    ThemeResponse updateTenant(UUID tenantId, ThemeRequest request);

    /** Il salone torna a usare il tema della piattaforma. */
    ThemeResponse resetTenant(UUID tenantId);

    /** Tema iniziale di un salone nuovo: quello della piattaforma con il template del suo settore. */
    void createForNewTenant(UUID tenantId, UiTemplate template);

    /** Template grafici che il frontend sa disegnare. */
    List<TemplateResponse> templates();
}
