package it.orbita.integration.service;

import it.orbita.integration.dto.IntegrationSettingsDto;

/** Accende e spegne API pubblica e webhook dell'azienda corrente. */
public interface IntegrationSettingsService {

    IntegrationSettingsDto get();

    IntegrationSettingsDto update(IntegrationSettingsDto request);
}
