package it.orbita.customer.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/**
 * Codici di errore degli account cliente. Il prefisso {@code SHOP_} resta quello di quando l'account
 * esisteva solo nel negozio: i codici sono stabili per chi usa le API.
 */
public enum CustomerErrorCode implements ErrorCode {
    ACCOUNT_EXISTS(HttpStatus.CONFLICT),
    ACCOUNT_LOGIN_FAILED(HttpStatus.UNAUTHORIZED),
    ACCOUNT_REQUIRED(HttpStatus.UNAUTHORIZED),
    ACCOUNT_LINK_EXPIRED(HttpStatus.UNPROCESSABLE_CONTENT),
    ACCOUNT_TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS);

    private final HttpStatus status;

    CustomerErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "SHOP_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
