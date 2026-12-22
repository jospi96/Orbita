package it.orbita.agenda.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore del modulo Agenda. */
public enum AgendaErrorCode implements ErrorCode {
    NO_SERVICE_SELECTED(HttpStatus.BAD_REQUEST),
    SLOT_NOT_AVAILABLE(HttpStatus.CONFLICT),
    ONLINE_BOOKING_BLOCKED(HttpStatus.UNPROCESSABLE_CONTENT),
    SERVICE_NOT_BOOKABLE_ONLINE(HttpStatus.UNPROCESSABLE_CONTENT),
    OPERATOR_NOT_ELIGIBLE(HttpStatus.UNPROCESSABLE_CONTENT),
    OPERATOR_NOT_BOOKABLE_ONLINE(HttpStatus.UNPROCESSABLE_CONTENT),
    REJECTION_WINDOW_EXPIRED(HttpStatus.CONFLICT),
    CANCELLATION_TOO_LATE(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_APPOINTMENT_STATE(HttpStatus.CONFLICT),
    DUPLICATE_NAME(HttpStatus.CONFLICT),
    SHIFT_OVERLAP(HttpStatus.CONFLICT),
    SERVICE_TOO_LONG(HttpStatus.UNPROCESSABLE_CONTENT),
    OPERATOR_ACCOUNT_NOT_VALID(HttpStatus.UNPROCESSABLE_CONTENT),
    OPERATOR_HAS_APPOINTMENTS(HttpStatus.CONFLICT),
    LOCATION_HAS_APPOINTMENTS(HttpStatus.CONFLICT);

    private final HttpStatus status;

    AgendaErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "AGENDA_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
