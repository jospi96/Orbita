package it.orbita.inventory.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore del magazzino. */
public enum InventoryErrorCode implements ErrorCode {
    DUPLICATE_WAREHOUSE(HttpStatus.CONFLICT),
    INSUFFICIENT_STOCK(HttpStatus.CONFLICT),
    INVALID_MOVEMENT(HttpStatus.UNPROCESSABLE_CONTENT),
    UNKNOWN_VARIANT(HttpStatus.UNPROCESSABLE_CONTENT),
    RESERVATION_CLOSED(HttpStatus.CONFLICT),
    RESERVATION_EXPIRED(HttpStatus.CONFLICT),
    LOT_REQUIRED(HttpStatus.UNPROCESSABLE_CONTENT),
    SERIALS_MISMATCH(HttpStatus.UNPROCESSABLE_CONTENT),
    DUPLICATE_SERIAL(HttpStatus.CONFLICT),
    DUPLICATE_SUPPLIER(HttpStatus.CONFLICT),
    INVALID_PURCHASE_ORDER(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_ORDER_FORMAT(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    InventoryErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "INVENTORY_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
