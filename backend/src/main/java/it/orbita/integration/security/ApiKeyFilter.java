package it.orbita.integration.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import it.orbita.integration.dto.ApiAccess;
import it.orbita.integration.exception.IntegrationErrorCode;
import it.orbita.integration.service.ApiKeyService;
import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.security.AttemptLimiter;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.web.ProblemWriter;

/**
 * Riconosce la chiave ({@code Authorization: Bearer} o {@code X-Api-Key}), imposta l'azienda della
 * richiesta e limita le chiamate al minuto di ogni chiave.
 */
class ApiKeyFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Api-Key";
    private static final String BEARER = "Bearer ";
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final ApiKeyService keys;
    private final ProblemWriter problems;
    private final AttemptLimiter calls;
    private final int perMinute;

    ApiKeyFilter(ApiKeyService keys, ProblemWriter problems, Clock clock, int perMinute) {
        this.keys = keys;
        this.problems = problems;
        this.calls = new AttemptLimiter(WINDOW, clock);
        this.perMinute = perMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<ApiAccess> access;
        try {
            access = secret(request).flatMap(keys::authenticate);
        } catch (OrbitaException e) {
            problems.write(response, e.getErrorCode(), String.valueOf(e.getMessage()));
            return;
        }
        if (access.isEmpty()) {
            problems.write(response, CommonErrorCode.AUTHENTICATION_REQUIRED, "Serve una chiave API valida");
            return;
        }
        String key = access.get().keyId().toString();
        Duration wait = calls.waitFor(key, perMinute);
        if (wait.isPositive()) {
            response.setHeader("Retry-After", String.valueOf(wait.toSeconds() + 1));
            problems.write(
                    response,
                    IntegrationErrorCode.TOO_MANY_REQUESTS,
                    "Troppe chiamate: al massimo " + perMinute + " al minuto per chiave");
            return;
        }
        calls.record(key);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new ApiKeyAuthentication(access.get()));
        SecurityContextHolder.setContext(context);
        TenantContext.set(access.get().tenantId());
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private static Optional<String> secret(HttpServletRequest request) {
        String header = request.getHeader(HEADER);
        if (header != null && !header.isBlank()) {
            return Optional.of(header.trim());
        }
        String authorization = request.getHeader("Authorization");
        return authorization != null && authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())
                ? Optional.of(authorization.substring(BEARER.length()).trim())
                : Optional.empty();
    }
}
