package it.orbita.shared.tenancy;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Legge il tenant dall'header {@code X-Tenant-ID}.
 * Provvisorio: in fase 2 il tenant sara' ricavato dal token e verificato sull'appartenenza.
 * Registrato da {@link it.orbita.shared.config.WebConfig}, non come bean, per evitare che venga
 * avvolto dai proxy di osservabilita' di Spring Modulith.
 */
public class TenantFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Tenant-ID";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HEADER);
        try {
            if (header != null && !header.isBlank()) {
                try {
                    TenantContext.set(UUID.fromString(header.trim()));
                } catch (IllegalArgumentException e) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, HEADER + " non valido");
                    return;
                }
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
