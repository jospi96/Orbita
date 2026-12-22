package it.orbita.consulting.service;

import java.util.List;
import java.util.UUID;

import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.ClientResponse;

/** Aziende clienti e referenti. */
public interface ClientCompanyService {

    /** Tutte, anche quelle non piu' attive, in ordine di nome. */
    List<ClientResponse> list();

    ClientResponse create(ClientRequest request);

    ClientResponse update(UUID id, ClientRequest request);
}
