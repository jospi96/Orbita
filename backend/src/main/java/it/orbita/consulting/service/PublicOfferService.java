package it.orbita.consulting.service;

import it.orbita.consulting.dto.OfferAnswerRequest;
import it.orbita.consulting.dto.OfferFile;
import it.orbita.consulting.dto.PublicOfferResponse;

/** L'offerta dal lato del cliente: chi ha il link segreto la legge e risponde. */
public interface PublicOfferService {

    PublicOfferResponse get(String token);

    /** Accetta o rifiuta; un'accettazione crea la commessa e in ogni caso l'azienda riceve un'email. */
    PublicOfferResponse answer(String token, OfferAnswerRequest request);

    OfferFile pdf(String token);
}
