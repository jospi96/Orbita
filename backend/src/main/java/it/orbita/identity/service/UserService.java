package it.orbita.identity.service;

import java.util.List;
import java.util.UUID;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.identity.dto.SetPasswordRequest;
import it.orbita.identity.dto.UpdateMemberRequest;

/** Staff del salone corrente e super admin della piattaforma. */
public interface UserService {

    List<MemberResponse> listMembers();

    /** Email degli amministratori attivi del salone corrente, per gli avvisi. */
    List<String> adminEmails();

    /** Aggiunge un membro al salone corrente, creando l'account se l'email e' nuova. */
    MemberResponse addMember(CreateUserRequest request);

    /** Cambia dati e profili di un membro; i dati dell'account solo se appartiene a questa sola azienda. */
    MemberResponse updateMember(UUID userId, UpdateMemberRequest request);

    /** Sceglie una password nuova per il membro e chiude le sue sessioni. */
    void setPassword(UUID userId, SetPasswordRequest request);

    /** Blocca l'accesso del membro a questa azienda, senza toccare le altre. */
    MemberResponse suspendMember(UUID userId);

    MemberResponse activateMember(UUID userId);

    /** Toglie l'utente dal salone corrente; l'account resta per gli altri saloni. */
    void removeMember(UUID userId);

    /** Aggiunge un membro a un salone scelto dal super admin, fuori dal contesto della richiesta. */
    MemberResponse addMemberToTenant(UUID tenantId, CreateUserRequest request);

    /** Crea il super admin se non ne esiste nessuno. Restituisce {@code true} se l'ha creato. */
    boolean createSuperAdminIfMissing(String email, String password, String displayName);
}
