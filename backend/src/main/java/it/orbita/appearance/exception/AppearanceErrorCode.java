package it.orbita.appearance.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Errori del modulo Aspetto. */
public enum AppearanceErrorCode implements ErrorCode {
    UNSUPPORTED_IMAGE(HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    IMAGE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE),
    WRONG_IMAGE_KIND(HttpStatus.BAD_REQUEST);

    private final HttpStatus status;

    AppearanceErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "APPEARANCE_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
