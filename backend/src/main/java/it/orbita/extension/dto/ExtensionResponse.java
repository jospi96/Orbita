package it.orbita.extension.dto;

import java.util.List;

import it.orbita.extension.model.ExtensionType;

/** Estensione disponibile, con il suo stato per l'azienda corrente. */
public record ExtensionResponse(
        String code,
        ExtensionType type,
        String displayName,
        String description,
        boolean enabled,
        List<ExtensionSettingResponse> settings) {}
