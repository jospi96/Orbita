package it.orbita.shared.tenancy;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.ProblemWriter;

/**
 * Decide il tenant della richiesta, dopo l'autenticazione.
 *
 * <ul>
 *   <li>Staff: il tenant e' quello del token. Un header {@code X-Tenant-ID} diverso viene rifiutato.
 *   <li>Super admin: puo' scegliere qualsiasi tenant con l'header; senza header lavora sulla
 *       piattaforma (tenant radice).
 *   <li>Richieste anonime (prenotazione online): il tenant arriva dall'header, che e' obbligatorio
 *       tranne che per {@code /api/v1/auth}. Senza questo controllo una richiesta anonima senza
 *       header finirebbe sul tenant radice, che vede i dati di tutti.
 * </ul>
 *
 * <p>Registrato nella catena di Spring Security da {@code SecurityConfig}, non come bean, per
 * evitare la doppia registrazione e i proxy di osservabilita' di Spring Modulith.
 */
public class TenantFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Tenant-ID";

    private final ProblemWriter problems;

    public TenantFilter(ProblemWriter problems) {
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(ApiPaths.API_V1 + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<UUID> header;
        try {
            header = parse(request.getHeader(HEADER));
        } catch (IllegalArgumentException e) {
            problems.write(response, CommonErrorCode.MALFORMED_REQUEST, HEADER + " non valido");
            return;
        }
        Optional<UUID> tenant;
        if (CurrentUser.isSuperAdmin()) {
            tenant = header.or(CurrentUser::tokenTenant);
        } else if (CurrentUser.id().isPresent()) {
            tenant = CurrentUser.tokenTenant();
            if (header.isPresent() && !header.equals(tenant)) {
                problems.write(
                        response, CommonErrorCode.TENANT_MISMATCH, "Il tenant richiesto non e' quello dell'accesso");
                return;
            }
            if (tenant.isEmpty()) {
                problems.write(response, CommonErrorCode.TENANT_REQUIRED, "L'accesso non indica un tenant");
                return;
            }
        } else {
            tenant = header;
            if (tenant.isEmpty() && !isTenantless(request)) {
                problems.write(response, CommonErrorCode.TENANT_REQUIRED, "Indicare il salone con l'header " + HEADER);
                return;
            }
        }
        try {
            tenant.ifPresent(TenantContext::set);
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private static boolean isTenantless(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith(ApiPaths.AUTH + "/")
                || path.startsWith(ApiPaths.PLATFORM + "/")
                || path.equals(ApiPaths.PLATFORM);
    }

    private static Optional<UUID> parse(String header) {
        return header == null || header.isBlank() ? Optional.empty() : Optional.of(UUID.fromString(header.trim()));
    }
}
