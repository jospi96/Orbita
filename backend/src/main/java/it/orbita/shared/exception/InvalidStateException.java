package it.orbita.shared.exception;

/** Operazione non consentita nello stato attuale della risorsa (transizione di stato non valida). */
public class InvalidStateException extends OrbitaException {

    private static final long serialVersionUID = 1L;

    public InvalidStateException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public InvalidStateException(String message) {
        this(CommonErrorCode.INVALID_STATE, message);
    }
}
