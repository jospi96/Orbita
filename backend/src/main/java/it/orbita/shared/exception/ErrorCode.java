package it.orbita.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Codice di errore stabile, esposto ai client nel campo {@code code} dei Problem Details.
 * Ogni modulo definisce i propri codici in un enum che implementa questa interfaccia.
 */
public interface ErrorCode {

    /** Codice leggibile e stabile, es. {@code AGENDA_SLOT_NOT_AVAILABLE}. */
    String code();

    /** Stato HTTP con cui l'errore viene restituito. */
    HttpStatus status();
}
