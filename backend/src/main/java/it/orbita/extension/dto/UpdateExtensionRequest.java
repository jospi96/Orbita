package it.orbita.extension.dto;

import java.util.Map;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Attivazione e parametri di un'estensione. Un parametro segreto lasciato vuoto mantiene il valore
 * gia' salvato, cosi' il client non deve mai conoscerlo.
 */
public record UpdateExtensionRequest(
        boolean enabled, @Nullable @Size(max = 50) Map<String, String> settings) {

    public Map<String, String> settingsOrEmpty() {
        return settings == null ? Map.of() : settings;
    }
}
