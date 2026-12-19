package it.orbita.shared.web;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.util.Locale;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.shared.exception.ErrorCode;

/**
 * Costruisce i Problem Details (RFC 9457) con {@code code} e {@code timestamp}. Lo usano
 * {@link GlobalExceptionHandler} e i filtri di sicurezza, che rispondono prima di Spring MVC.
 */
@Component
public class ProblemWriter {

    static final String PROBLEM_TYPE_PREFIX = "urn:orbita:problem:";

    private final Clock clock;
    private final JsonMapper json;

    public ProblemWriter(Clock clock, JsonMapper json) {
        this.clock = clock;
        this.json = json;
    }

    public ProblemDetail problem(ErrorCode code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
        problem.setType(URI.create(
                PROBLEM_TYPE_PREFIX + code.code().toLowerCase(Locale.ROOT).replace('_', '-')));
        problem.setTitle(code.status().getReasonPhrase());
        problem.setProperty("code", code.code());
        problem.setProperty("timestamp", clock.instant());
        return problem;
    }

    /** Scrive il problema direttamente sulla risposta, per i filtri fuori da Spring MVC. */
    public void write(HttpServletResponse response, ErrorCode code, String detail) throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        json.writeValue(response.getOutputStream(), problem(code, detail));
    }
}
