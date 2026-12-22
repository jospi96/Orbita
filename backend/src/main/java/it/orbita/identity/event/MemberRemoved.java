package it.orbita.identity.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/** Un utente non fa piu' parte di un'azienda. Pubblicato nella transazione che lo toglie. */
@Externalized("orbita.identity.member-removed::#{tenantId()}")
public record MemberRemoved(UUID tenantId, UUID userId) {}
