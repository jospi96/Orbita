package it.orbita.consulting.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore della consulenza. */
public enum ConsultingErrorCode implements ErrorCode {
    DUPLICATE_CLIENT(HttpStatus.CONFLICT),
    INVALID_CLIENT(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_OFFER(HttpStatus.UNPROCESSABLE_CONTENT),
    OFFER_STATE(HttpStatus.CONFLICT),
    OFFER_CHANGED(HttpStatus.CONFLICT),
    OFFER_EXPIRED(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_PROJECT(HttpStatus.UNPROCESSABLE_CONTENT),
    PROJECT_CLOSED(HttpStatus.CONFLICT);

    private final HttpStatus status;

    ConsultingErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "CONSULTING_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
