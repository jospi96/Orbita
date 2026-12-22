package it.orbita.billing.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore della fatturazione. */
public enum BillingErrorCode implements ErrorCode {
    /** Mancano i dati dell'azienda: vanno compilati prima di emettere documenti. */
    NOT_CONFIGURED(HttpStatus.CONFLICT),
    INVALID_SETTINGS(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_SERIES(HttpStatus.UNPROCESSABLE_CONTENT),
    /** I dati del cliente non bastano per una fattura elettronica. */
    INVALID_RECIPIENT(HttpStatus.UNPROCESSABLE_CONTENT),
    EMPTY_INVOICE(HttpStatus.UNPROCESSABLE_CONTENT),
    ALREADY_INVOICED(HttpStatus.CONFLICT),
    ORDER_NOT_PAID(HttpStatus.CONFLICT),
    DOCUMENT_STATE(HttpStatus.CONFLICT),
    INVALID_PERIOD(HttpStatus.UNPROCESSABLE_CONTENT),
    /** Nessun intermediario attivo tra le estensioni. */
    PROVIDER_MISSING(HttpStatus.CONFLICT),
    /** L'intermediario non risponde o rifiuta la richiesta. */
    PROVIDER_FAILED(HttpStatus.BAD_GATEWAY);

    private final HttpStatus status;

    BillingErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "BILLING_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
