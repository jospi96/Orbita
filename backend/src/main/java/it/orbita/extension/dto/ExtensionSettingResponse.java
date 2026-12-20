package it.orbita.extension.dto;

import org.jspecify.annotations.Nullable;

/**
 * Parametro di un'estensione con il valore dell'azienda. Per i parametri segreti {@code value} e'
 * sempre nullo e {@code configured} dice se un valore e' gia' stato salvato.
 */
public record ExtensionSettingResponse(
        String key,
        String label,
        boolean secret,
        boolean required,
        @Nullable String value,
        boolean configured) {}
