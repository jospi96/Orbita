package it.orbita.product.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore del catalogo prodotti. */
public enum ProductErrorCode implements ErrorCode {
    DUPLICATE_NAME(HttpStatus.CONFLICT),
    DUPLICATE_CODE(HttpStatus.CONFLICT),
    LANGUAGE_NOT_ENABLED(HttpStatus.UNPROCESSABLE_CONTENT),
    DEFAULT_TRANSLATION_REQUIRED(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_VARIANT_VALUES(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_CATEGORY_PARENT(HttpStatus.UNPROCESSABLE_CONTENT),
    NOT_PUBLISHABLE(HttpStatus.UNPROCESSABLE_CONTENT),
    IN_USE(HttpStatus.CONFLICT),
    INVALID_CSV(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    ProductErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "PRODUCT_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
