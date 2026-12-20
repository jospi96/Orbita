package it.orbita.extension.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore del modulo estensioni. */
public enum ExtensionErrorCode implements ErrorCode {
    MISSING_SETTING(HttpStatus.UNPROCESSABLE_CONTENT),
    UNKNOWN_SETTING(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    ExtensionErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "EXTENSION_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
