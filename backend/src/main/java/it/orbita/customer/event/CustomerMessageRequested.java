package it.orbita.customer.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Email gia' scritta per un cliente che ha un account (verifica dell'indirizzo, nuova password, risposta
 * dell'assistenza). Il modulo Notifiche la mette in coda.
 *
 * @param referenceId account o richiesta a cui si riferisce
 */
@Externalized("orbita.customer.message-requested::#{tenantId()}")
public record CustomerMessageRequested(
        UUID tenantId, UUID referenceId, String recipientName, String email, String subject, String body) {}
