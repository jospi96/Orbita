package it.orbita.extension.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import it.orbita.extension.dto.ExtensionResponse;
import it.orbita.extension.dto.UpdateExtensionRequest;
import it.orbita.extension.model.ExtensionType;

/** Estensioni disponibili e loro stato per l'azienda corrente. */
public interface ExtensionService {

    /** Tutte le estensioni disponibili, o solo quelle di un tipo, con lo stato dell'azienda. */
    List<ExtensionResponse> list(@Nullable ExtensionType type);

    /** Attiva o disattiva un'estensione e ne salva i parametri. */
    ExtensionResponse update(String code, UpdateExtensionRequest request);

    /** Vero se l'estensione esiste ed e' attiva per l'azienda corrente. */
    boolean isEnabled(String code);

    /**
     * Parametri dell'estensione, segreti compresi, solo se e' attiva: e' il punto d'accesso del
     * codice operativo dell'estensione. Non va mai esposto ai client.
     */
    Optional<Map<String, String>> configuration(String code);
}
