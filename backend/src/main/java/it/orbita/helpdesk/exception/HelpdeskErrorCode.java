package it.orbita.helpdesk.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore dell'assistenza. */
public enum HelpdeskErrorCode implements ErrorCode {
    /** L'ordine o l'appuntamento indicato non esiste o non e' del cliente. */
    INVALID_REFERENCE(HttpStatus.UNPROCESSABLE_CONTENT),
    REQUEST_CLOSED(HttpStatus.CONFLICT),
    CONVERSATION_FULL(HttpStatus.CONFLICT),
    TOO_MANY_MESSAGES(HttpStatus.TOO_MANY_REQUESTS);

    private final HttpStatus status;

    HelpdeskErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "SUPPORT_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
