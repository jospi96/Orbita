package it.orbita.platform.service;

import it.orbita.platform.dto.PlatformSettingsRequest;
import it.orbita.platform.dto.PlatformSettingsResponse;

/** Parametri globali della piattaforma. */
public interface PlatformSettingsService {

    PlatformSettingsResponse get();

    PlatformSettingsResponse update(PlatformSettingsRequest request);
}
