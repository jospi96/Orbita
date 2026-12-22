package it.orbita.integration.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore delle integrazioni. */
public enum IntegrationErrorCode implements ErrorCode {
    /** L'azienda non ha attivato l'API pubblica. */
    API_DISABLED(HttpStatus.FORBIDDEN),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS),
    INVALID_WEBHOOK_URL(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_KEY(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    IntegrationErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "INTEGRATION_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
