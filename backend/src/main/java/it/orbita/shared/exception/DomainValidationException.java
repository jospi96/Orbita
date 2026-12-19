package it.orbita.shared.exception;

/** Invariante di dominio violata alla costruzione o modifica di un'entita'. */
public class DomainValidationException extends OrbitaException {

    private static final long serialVersionUID = 1L;

    public DomainValidationException(String message) {
        super(CommonErrorCode.VALIDATION_FAILED, message);
    }
}
