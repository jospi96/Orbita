package it.orbita.integration.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.integration.model.DeliveryStatus;
import it.orbita.integration.model.WebhookEvent;
import it.orbita.shared.entity.TenantScopedEntity;

/** Messaggio da consegnare a un webhook, con i suoi tentativi. */
@Entity
@Table(name = "integration_webhook_delivery")
public class WebhookDelivery extends TenantScopedEntity {

    /** Attese prima di riprovare: in tutto un giorno e mezzo, per dare tempo di sistemare un guasto. */
    private static final List<Duration> RETRIES = List.of(
            Duration.ofMinutes(1),
            Duration.ofMinutes(5),
            Duration.ofMinutes(30),
            Duration.ofHours(2),
            Duration.ofHours(8),
            Duration.ofHours(24));

    private static final int MAX_ERROR = 300;

    @Column(name = "webhook_id", nullable = false, updatable = false)
    private UUID webhookId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private WebhookEvent event;

    @Column(nullable = false, length = 500_000, updatable = false)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryStatus status = DeliveryStatus.PENDING;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at")
    private @Nullable Instant nextAttemptAt;

    @Column(name = "response_code")
    private @Nullable Integer responseCode;

    @Column(length = MAX_ERROR)
    private @Nullable String error;

    @Column(name = "delivered_at")
    private @Nullable Instant deliveredAt;

    protected WebhookDelivery() {}

    public WebhookDelivery(UUID webhookId, WebhookEvent event, String body, Instant now) {
        this.webhookId = webhookId;
        this.event = event;
        this.body = body;
        this.nextAttemptAt = now;
    }

    public boolean isDue(Instant now) {
        return status == DeliveryStatus.PENDING && nextAttemptAt != null && !nextAttemptAt.isAfter(now);
    }

    /** Prende in carico il tentativo: se il server si ferma a meta', un altro giro riparte da {@code until}. */
    public void claim(Instant until) {
        this.nextAttemptAt = until;
    }

    public void delivered(int responseCode, Instant now) {
        this.attempts++;
        this.status = DeliveryStatus.DELIVERED;
        this.responseCode = responseCode;
        this.error = null;
        this.deliveredAt = now;
        this.nextAttemptAt = null;
    }

    public void failed(@Nullable Integer responseCode, String error, Instant now) {
        this.responseCode = responseCode;
        this.error = error.length() > MAX_ERROR ? error.substring(0, MAX_ERROR) : error;
        if (attempts < RETRIES.size()) {
            this.nextAttemptAt = now.plus(RETRIES.get(attempts));
        } else {
            giveUp();
        }
        this.attempts++;
    }

    /** Webhook spento prima della consegna. */
    public void abandon(String reason) {
        this.error = reason;
        giveUp();
    }

    private void giveUp() {
        this.status = DeliveryStatus.FAILED;
        this.nextAttemptAt = null;
    }

    /** Rimanda lo stesso messaggio, con lo stesso id, da capo con i tentativi. */
    public void retry(Instant now) {
        this.status = DeliveryStatus.PENDING;
        this.attempts = 0;
        this.nextAttemptAt = now;
    }

    public UUID getWebhookId() {
        return webhookId;
    }

    public WebhookEvent getEvent() {
        return event;
    }

    public String getBody() {
        return body;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public @Nullable Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public @Nullable Integer getResponseCode() {
        return responseCode;
    }

    public @Nullable String getError() {
        return error;
    }

    public @Nullable Instant getDeliveredAt() {
        return deliveredAt;
    }
}
