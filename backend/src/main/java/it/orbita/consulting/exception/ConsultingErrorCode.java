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
    PROJECT_CLOSED(HttpStatus.CONFLICT),
    PROJECT_LINE_USED(HttpStatus.CONFLICT),
    OUT_OF_GROUP(HttpStatus.UNPROCESSABLE_CONTENT),
    DUPLICATE_ACTIVITY(HttpStatus.CONFLICT),
    TIMESHEET_STATE(HttpStatus.CONFLICT),
    /** Lavoro gia' in fattura: prima serve una nota di credito. */
    ALREADY_INVOICED(HttpStatus.CONFLICT),
    INVOICE_CREDITED(HttpStatus.CONFLICT),
    /** La proposta e' cambiata mentre la si guardava. */
    PROPOSAL_CHANGED(HttpStatus.CONFLICT),
    INVALID_INVOICE(HttpStatus.UNPROCESSABLE_CONTENT),
    HOURS_ANSWERED(HttpStatus.CONFLICT),
    HOURS_CHANGED(HttpStatus.CONFLICT),
    INVALID_HOURS(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_PERIOD(HttpStatus.UNPROCESSABLE_CONTENT);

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
