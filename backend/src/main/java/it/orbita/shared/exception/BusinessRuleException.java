package it.orbita.shared.exception;

/** Violazione di una regola di business (es. slot non disponibile, finestra di rifiuto scaduta). */
public class BusinessRuleException extends OrbitaException {

    private static final long serialVersionUID = 1L;

    public BusinessRuleException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public BusinessRuleException(String message) {
        this(CommonErrorCode.BUSINESS_RULE_VIOLATION, message);
    }
}
