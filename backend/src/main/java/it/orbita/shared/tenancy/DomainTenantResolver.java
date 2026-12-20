package it.orbita.shared.tenancy;

import java.util.Optional;
import java.util.UUID;

/**
 * Trova l'azienda a cui appartiene un dominio del negozio online. Lo realizza il modulo e-commerce;
 * il filtro dei tenant lo usa per le richieste anonime alla vetrina, che non portano un header.
 */
public interface DomainTenantResolver {

    Optional<UUID> resolve(String domain);
}
