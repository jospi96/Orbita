package it.orbita.shared.web;

import java.time.Clock;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.exception.ErrorCode;
import it.orbita.shared.exception.OrbitaException;

/**
 * Traduce tutte le eccezioni in risposte RFC 9457 (Problem Details) coerenti:
 * {@code type}, {@code title}, {@code status}, {@code detail} piu' {@code code} (stabile, per i
 * client), {@code timestamp} e, per gli errori di validazione, l'elenco {@code errors} per campo.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;
    private final ProblemWriter problems;

    public GlobalExceptionHandler(Clock clock, ProblemWriter problems) {
        this.clock = clock;
        this.problems = problems;
    }

    /** Errore di validazione di un singolo campo. */
    public record FieldViolation(String field, String message) {}

    @ExceptionHandler(OrbitaException.class)
    ProblemDetail handleOrbita(OrbitaException ex) {
        return problem(ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        return problem(
                CommonErrorCode.CONCURRENT_MODIFICATION,
                "La risorsa e' stata modificata da un'altra operazione: ricaricare e riprovare");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Violazione di integrita' dei dati", ex);
        return problem(
                CommonErrorCode.DATA_INTEGRITY_VIOLATION,
                "L'operazione viola un vincolo dei dati (duplicato o sovrapposizione)");
    }

    /**
     * Permesso mancante su un metodo {@code @PreAuthorize}: 401 se la richiesta e' anonima, 403 se
     * l'utente e' autenticato ma non ha il permesso.
     */
    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return problem(CommonErrorCode.AUTHENTICATION_REQUIRED, "Accesso richiesto");
        }
        return problem(CommonErrorCode.ACCESS_DENIED, "Permesso mancante per questa operazione");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex) {
        log.error("Errore non gestito", ex);
        return problem(CommonErrorCode.INTERNAL_ERROR, "Errore interno: riprovare piu' tardi");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::toViolation)
                .toList();
        ProblemDetail body = problem(CommonErrorCode.VALIDATION_FAILED, "Richiesta non valida");
        body.setProperty("errors", errors);
        return ResponseEntity.status(body.getStatus()).body(body);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new FieldViolation(
                                result.getMethodParameter().getParameterName(), error.getDefaultMessage())))
                .toList();
        ProblemDetail body = problem(CommonErrorCode.VALIDATION_FAILED, "Richiesta non valida");
        body.setProperty("errors", errors);
        return ResponseEntity.status(body.getStatus()).body(body);
    }

    /** Arricchisce anche gli errori gestiti da Spring MVC (400 malformati, 404, 405...) con code e timestamp. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem && problem.getProperties() == null) {
            problem.setProperty(
                    "code",
                    statusCode.is4xxClientError()
                            ? CommonErrorCode.MALFORMED_REQUEST.code()
                            : CommonErrorCode.INTERNAL_ERROR.code());
            problem.setProperty("timestamp", clock.instant());
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private ProblemDetail problem(ErrorCode code, String detail) {
        return problems.problem(code, detail);
    }

    private static FieldViolation toViolation(FieldError error) {
        return new FieldViolation(error.getField(), error.getDefaultMessage());
    }
}
