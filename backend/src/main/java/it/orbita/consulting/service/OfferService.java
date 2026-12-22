package it.orbita.consulting.service;

import java.util.List;
import java.util.UUID;

import it.orbita.consulting.dto.OfferFile;
import it.orbita.consulting.dto.OfferOutcomeRequest;
import it.orbita.consulting.dto.OfferRequest;
import it.orbita.consulting.dto.OfferResponse;

/** Offerte ai clienti, dal lato dell'azienda. */
public interface OfferService {

    /** Tutte, dalla piu' recente. */
    List<OfferResponse> list();

    OfferResponse get(UUID id);

    OfferResponse create(OfferRequest request);

    /** Riporta l'offerta in bozza: il link non vale finche' non la si rimanda. */
    OfferResponse update(UUID id, OfferRequest request);

    /** Mette in coda l'email con il PDF e apre il link del cliente. */
    OfferResponse send(UUID id);

    /** Scrive la risposta avuta a voce o per email; se e' un si', nasce la commessa. */
    OfferResponse recordOutcome(UUID id, OfferOutcomeRequest request);

    OfferResponse cancel(UUID id);

    OfferFile pdf(UUID id);
}
