package it.orbita.payroll.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore dei cedolini. */
public enum PayrollErrorCode implements ErrorCode {
    INVALID_RULES(HttpStatus.UNPROCESSABLE_CONTENT),
    DUPLICATE_RULES(HttpStatus.CONFLICT),
    DUPLICATE_NAME(HttpStatus.CONFLICT),
    IN_USE(HttpStatus.CONFLICT),
    /** Il mese e' chiuso: non si cambia piu'. */
    MONTH_CLOSED(HttpStatus.CONFLICT),
    /** L'operazione non si puo' fare con il mese in questo stato. */
    MONTH_STATE(HttpStatus.CONFLICT),
    INVALID_ENTRY(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    PayrollErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "PAYROLL_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
