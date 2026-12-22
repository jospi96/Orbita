package it.orbita.integration.dto.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Corpo di un webhook. {@code id} resta lo stesso nei tentativi successivi, cosi' chi riceve puo'
 * scartare i doppioni.
 *
 * @param type nome dell'evento, es. {@code order.paid}
 * @param data l'ordine, il prodotto o la giacenza com'e' adesso, nello stesso formato dell'API
 */
public record WebhookMessage(UUID id, String type, Instant createdAt, Object data) {}
