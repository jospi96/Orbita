package it.orbita.workforce.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore della gestione del personale. */
public enum WorkforceErrorCode implements ErrorCode {
    DUPLICATE_EMPLOYEE(HttpStatus.CONFLICT),
    ACCOUNT_NOT_VALID(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_MANAGER(HttpStatus.UNPROCESSABLE_CONTENT),
    KIND_LOCKED(HttpStatus.CONFLICT),
    DUPLICATE_AGREEMENT(HttpStatus.CONFLICT),
    AGREEMENT_IN_USE(HttpStatus.CONFLICT),
    INVALID_AGREEMENT(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_CONTRACT(HttpStatus.UNPROCESSABLE_CONTENT),
    CONTRACT_OVERLAP(HttpStatus.CONFLICT),
    NO_EMPLOYEE_CARD(HttpStatus.UNPROCESSABLE_CONTENT),
    ABSENCE_STATE(HttpStatus.CONFLICT),
    ABSENCE_OVERLAP(HttpStatus.CONFLICT),
    INVALID_ABSENCE(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_EQUIPMENT(HttpStatus.UNPROCESSABLE_CONTENT),
    EQUIPMENT_COST_REQUIRED(HttpStatus.UNPROCESSABLE_CONTENT),
    EQUIPMENT_REQUEST_STATE(HttpStatus.CONFLICT),
    EQUIPMENT_RETURNED(HttpStatus.CONFLICT),
    LICENSE_FULL(HttpStatus.CONFLICT),
    LICENSE_WITHOUT_RENEWAL(HttpStatus.CONFLICT),
    INVALID_EXPENSE(HttpStatus.UNPROCESSABLE_CONTENT),
    EXPENSE_STATE(HttpStatus.CONFLICT);

    private final HttpStatus status;

    WorkforceErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "WORKFORCE_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
