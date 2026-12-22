package it.orbita.customer.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Email gia' scritta dell'area cliente: verifica dell'indirizzo, nuova password, risposta dell'assistenza al
 * cliente, sua domanda allo staff. Il modulo Notifiche la mette in coda.
 *
 * @param referenceId account o richiesta a cui si riferisce
 */
@Externalized("orbita.customer.message-requested::#{tenantId()}")
public record CustomerMessageRequested(
        UUID tenantId, UUID referenceId, String recipientName, String email, String subject, String body) {}
