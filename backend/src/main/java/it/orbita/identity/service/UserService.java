package it.orbita.identity.service;

import java.util.List;
import java.util.UUID;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.identity.dto.UpdateRolesRequest;

/** Staff del salone corrente e super admin della piattaforma. */
public interface UserService {

    List<MemberResponse> listMembers();

    /** Aggiunge un membro al salone corrente, creando l'account se l'email e' nuova. */
    MemberResponse addMember(CreateUserRequest request);

    MemberResponse updateRoles(UUID userId, UpdateRolesRequest request);

    /** Toglie l'utente dal salone corrente; l'account resta per gli altri saloni. */
    void removeMember(UUID userId);

    /** Aggiunge un membro a un salone scelto dal super admin, fuori dal contesto della richiesta. */
    MemberResponse addMemberToTenant(UUID tenantId, CreateUserRequest request);

    /** Crea il super admin se non ne esiste nessuno. Restituisce {@code true} se l'ha creato. */
    boolean createSuperAdminIfMissing(String email, String password, String displayName);
}
