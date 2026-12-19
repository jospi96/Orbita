package it.orbita.platform.service;

import it.orbita.platform.dto.PlatformSettingsRequest;
import it.orbita.platform.dto.PlatformSettingsResponse;

/** Parametri globali della piattaforma. */
public interface PlatformSettingsService {

    /** Parametri globali correnti. */
    PlatformSettingsResponse get();

    /** Modifica i parametri globali e lo annota nel registro attivita'. */
    PlatformSettingsResponse update(PlatformSettingsRequest request);
}
