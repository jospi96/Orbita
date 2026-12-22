package it.orbita.report.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore dei report. */
public enum ReportErrorCode implements ErrorCode {
    /** Date al contrario o periodo troppo lungo. */
    INVALID_PERIOD(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    ReportErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "REPORT_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
