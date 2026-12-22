package it.orbita.marketplace.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore dei marketplace. */
public enum MarketplaceErrorCode implements ErrorCode {
    INVALID_CHANNEL(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    MarketplaceErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "MARKETPLACE_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
