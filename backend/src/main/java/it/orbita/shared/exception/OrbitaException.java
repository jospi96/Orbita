package it.orbita.shared.exception;

import java.util.Objects;

/**
 * Radice delle eccezioni applicative. Porta un {@link ErrorCode} che decide lo stato HTTP e il
 * codice restituito al client: i service lanciano eccezioni di dominio, mai eccezioni HTTP.
 */
public class OrbitaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient ErrorCode errorCode;

    public OrbitaException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
    }

    public OrbitaException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
