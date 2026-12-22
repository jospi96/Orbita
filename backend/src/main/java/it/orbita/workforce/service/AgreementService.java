package it.orbita.workforce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.workforce.dto.AgreementRequest;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.dto.AgreementTemplate;

/** Contratti nazionali applicati dall'azienda corrente. */
public interface AgreementService {

    List<AgreementResponse> list();

    /** Contratti gia' compilati da cui partire. */
    List<AgreementTemplate> templates();

    AgreementResponse create(AgreementRequest request);

    AgreementResponse update(UUID id, AgreementRequest request);

    /** Solo se nessuno lo usa. */
    void delete(UUID id);
}
