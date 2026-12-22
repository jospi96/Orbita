package it.orbita.billing.dto;

import java.time.Instant;
import java.util.UUID;

/** Vendita o rimborso rimasto senza documento, con il motivo. */
public record BillingIssueResponse(
        UUID id, UUID orderId, String orderNumber, boolean refund, String message, Instant createdAt) {}
