package it.orbita.helpdesk.service;

import it.orbita.helpdesk.dto.AssistantCheckResponse;
import it.orbita.helpdesk.dto.SupportSettingsRequest;
import it.orbita.helpdesk.dto.SupportSettingsResponse;

/** Dove arrivano le domande dei clienti. */
public interface SupportSettingsService {

    SupportSettingsResponse get();

    SupportSettingsResponse update(SupportSettingsRequest request);

    /** Fa una domanda di prova all'assistente automatico. */
    AssistantCheckResponse checkAssistant();
}
