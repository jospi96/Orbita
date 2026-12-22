package it.orbita.billing.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/** Pubblicato quando lo SDI (o l'intermediario) scarta un documento: va corretto e inviato di nuovo. */
@Externalized("orbita.billing.invoice-rejected::#{tenantId()}")
public record InvoiceRejected(UUID tenantId, UUID documentId, String number, String reason) {}
