package it.orbita.identity.service.impl;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.identity.model.Permission;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

/**
 * Cosa puo' concedere chi gestisce gli utenti: solo permessi che ha. Senza questa regola chi ha un
 * profilo con la sola gestione utenti potrebbe nominarsi un amministratore.
 */
@Service
class GrantServiceImpl {

    private final TenantService tenants;

    GrantServiceImpl(TenantService tenants) {
        this.tenants = tenants;
    }

    Set<ModuleCode> activeModules() {
        return tenants.get(TenantContext.require()).modules();
    }

    /** Vero se chi chiama ha tutti questi permessi; quelli dei moduli spenti non contano. */
    boolean canGrant(Collection<Permission> permissions, Set<ModuleCode> modules) {
        // Fuori da una richiesta (dati demo, primo avvio) non c'e' un utente da limitare.
        return CurrentUser.id().isEmpty()
                || CurrentUser.isSuperAdmin()
                || permissions.stream()
                        .filter(permission -> permission.availableWith(modules))
                        .allMatch(permission -> CurrentUser.hasAuthority(permission.name()));
    }

    void requireGrantable(Collection<Permission> permissions) {
        if (!canGrant(permissions, activeModules())) {
            throw new OrbitaException(
                    IdentityErrorCode.PERMISSION_NOT_GRANTABLE,
                    "Non puoi gestire profili o utenti con permessi che tu non hai");
        }
    }

    /** Permessi che chi chiama puo' mettere in un profilo personalizzato. */
    Set<Permission> grantable() {
        Set<ModuleCode> modules = activeModules();
        return Arrays.stream(Permission.values())
                .filter(Permission::assignable)
                .filter(permission -> permission.availableWith(modules))
                .filter(permission -> canGrant(Set.of(permission), modules))
                .collect(Collectors.toUnmodifiableSet());
    }
}
