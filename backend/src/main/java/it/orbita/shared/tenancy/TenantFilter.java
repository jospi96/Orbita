package it.orbita.shared.tenancy;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.ObjectProvider;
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
 *   <li>Super admin: puo' scegliere qualsiasi tenant con l'header; senza header usa solo le API della
 *       piattaforma, perche' sul tenant radice vedrebbe insieme i dati di tutti e scriverebbe senza azienda.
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
    public static final String SHOP_DOMAIN_HEADER = "X-Shop-Domain";

    private final ProblemWriter problems;
    private final ObjectProvider<TenantStatus> status;
    private final ObjectProvider<DomainTenantResolver> domains;

    public TenantFilter(
            ProblemWriter problems, ObjectProvider<TenantStatus> status, ObjectProvider<DomainTenantResolver> domains) {
        this.problems = problems;
        this.status = status;
        this.domains = domains;
    }

    /** Dominio del negozio: l'header {@code X-Shop-Domain} (frontend dietro un proxy) o l'host della richiesta. */
    public static String shopDomain(HttpServletRequest request) {
        String header = request.getHeader(SHOP_DOMAIN_HEADER);
        String host = header == null || header.isBlank() ? request.getServerName() : header;
        String bare = host.trim().toLowerCase(java.util.Locale.ROOT);
        int port = bare.lastIndexOf(':');
        return port > 0 && bare.indexOf(']') < 0 ? bare.substring(0, port) : bare;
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
        Optional<UUID> tenant = chooseTenant(request, response, header);
        if (tenant == null) {
            return;
        }
        if (tenant.isPresent() && isSuspended(tenant.get(), request)) {
            problems.write(response, CommonErrorCode.TENANT_SUSPENDED, "Il salone e' sospeso: contattare l'assistenza");
            return;
        }
        try {
            tenant.ifPresent(TenantContext::set);
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * Il tenant della richiesta, o {@code null} se ha gia' risposto con un errore. Staff: quello del
     * token; super admin: quello dell'header; anonimi: l'header o, per la vetrina, il dominio.
     */
    private Optional<UUID> chooseTenant(HttpServletRequest request, HttpServletResponse response, Optional<UUID> header)
            throws IOException {
        if (CurrentUser.isSuperAdmin()) {
            return tenantOfSuperAdmin(request, response, header);
        }
        if (CurrentUser.id().isPresent()) {
            Optional<UUID> tenant = CurrentUser.tokenTenant();
            if (header.isPresent() && !header.equals(tenant)) {
                problems.write(
                        response, CommonErrorCode.TENANT_MISMATCH, "Il tenant richiesto non e' quello dell'accesso");
                return null;
            }
            if (tenant.isEmpty()) {
                problems.write(response, CommonErrorCode.TENANT_REQUIRED, "L'accesso non indica un tenant");
                return null;
            }
            return tenant;
        }
        // Per la vetrina conta il dominio: un X-Tenant-ID rimasto da un altro negozio non deve contare.
        Optional<UUID> tenant = isShop(request) ? tenantOfShopDomain(request).or(() -> header) : header;
        if (tenant.isEmpty() && (isShop(request) || !isTenantless(request))) {
            problems.write(
                    response,
                    CommonErrorCode.TENANT_REQUIRED,
                    isShop(request)
                            ? "Nessun negozio per questo indirizzo"
                            : "Indicare il salone con l'header " + HEADER);
            return null;
        }
        return tenant;
    }

    private Optional<UUID> tenantOfSuperAdmin(
            HttpServletRequest request, HttpServletResponse response, Optional<UUID> header) throws IOException {
        Optional<UUID> tenant = header.or(CurrentUser::tokenTenant);
        if (tenant.isEmpty() && isShop(request)) {
            return tenantOfShopDomain(request);
        }
        if (tenant.isEmpty() && !isTenantless(request)) {
            problems.write(response, CommonErrorCode.TENANT_REQUIRED, "Scegli prima l'azienda su cui lavorare");
            return null;
        }
        return tenant;
    }

    private static boolean isShop(HttpServletRequest request) {
        return request.getRequestURI().startsWith(ApiPaths.SHOP + "/");
    }

    /** Per la vetrina il tenant e' quello del dominio (le richieste anonime non portano l'header). */
    private Optional<UUID> tenantOfShopDomain(HttpServletRequest request) {
        DomainTenantResolver resolver = domains.getIfAvailable();
        return resolver == null ? Optional.empty() : resolver.resolve(shopDomain(request));
    }

    /** Il super admin lavora anche sui saloni sospesi; accesso, tema e immagini restano aperti. */
    private boolean isSuspended(UUID tenant, HttpServletRequest request) {
        if (CurrentUser.isSuperAdmin() || isTenantless(request)) {
            return false;
        }
        TenantStatus checker = status.getIfAvailable();
        return checker != null && !checker.isActive(tenant);
    }

    private static boolean isTenantless(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith(ApiPaths.AUTH + "/")
                || path.startsWith(ApiPaths.PLATFORM + "/")
                || path.equals(ApiPaths.PLATFORM)
                || path.startsWith(ApiPaths.ADMIN + "/")
                || path.equals(ApiPaths.APPEARANCE)
                || path.startsWith(ApiPaths.MEDIA + "/");
    }

    private static Optional<UUID> parse(String header) {
        return header == null || header.isBlank() ? Optional.empty() : Optional.of(UUID.fromString(header.trim()));
    }
}
