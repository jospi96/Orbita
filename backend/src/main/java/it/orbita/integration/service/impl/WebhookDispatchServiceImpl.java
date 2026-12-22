package it.orbita.integration.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.integration.dao.WebhookDeliveryRepository;
import it.orbita.integration.dao.WebhookRepository;
import it.orbita.integration.dto.api.WebhookMessage;
import it.orbita.integration.entity.Webhook;
import it.orbita.integration.entity.WebhookDelivery;
import it.orbita.integration.model.WebhookEvent;
import it.orbita.integration.service.PublicApiService;
import it.orbita.integration.service.WebhookDispatchService;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;

/**
 * Coda dei webhook. La chiamata HTTP avviene fuori dalle transazioni: un server lento dell'azienda
 * non deve tenere occupata una connessione al database.
 */
@Service
@Transactional(readOnly = true)
class WebhookDispatchServiceImpl implements WebhookDispatchService {

    private static final Logger LOG = LoggerFactory.getLogger(WebhookDispatchServiceImpl.class);
    private static final int BATCH = 100;
    /** Oltre il tempo massimo di una chiamata, cosi' due giri non mandano lo stesso messaggio. */
    private static final Duration CLAIM = Duration.ofMinutes(10);

    private static final Duration KEEP = Duration.ofDays(30);

    private final WebhookRepository webhooks;
    private final WebhookDeliveryRepository deliveries;
    private final IntegrationSettingsServiceImpl settings;
    private final WebhookSenderServiceImpl sender;
    private final PublicApiService api;
    private final TenantTransactions transactions;
    private final TenantStatus tenantStatus;
    private final JsonMapper json;
    private final Clock clock;

    WebhookDispatchServiceImpl(
            WebhookRepository webhooks,
            WebhookDeliveryRepository deliveries,
            IntegrationSettingsServiceImpl settings,
            WebhookSenderServiceImpl sender,
            PublicApiService api,
            TenantTransactions transactions,
            TenantStatus tenantStatus,
            JsonMapper json,
            Clock clock) {
        this.webhooks = webhooks;
        this.deliveries = deliveries;
        this.settings = settings;
        this.sender = sender;
        this.api = api;
        this.transactions = transactions;
        this.tenantStatus = tenantStatus;
        this.json = json;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void orderChanged(UUID tenantId, WebhookEvent event, UUID orderId) {
        publish(tenantId, event, () -> api.order(orderId));
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void productChanged(UUID tenantId, UUID productId) {
        publish(tenantId, WebhookEvent.PRODUCT_CHANGED, () -> api.product(productId));
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void stockChanged(UUID tenantId, UUID variantId) {
        publish(tenantId, WebhookEvent.STOCK_CHANGED, () -> api.stockOf(variantId));
    }

    /** I dati si leggono solo se qualcuno li aspetta: quasi tutte le aziende non hanno webhook. */
    private void publish(UUID tenantId, WebhookEvent event, Supplier<Object> data) {
        transactions.inTenant(tenantId, () -> {
            List<Webhook> interested = webhooks.findByActiveTrue().stream()
                    .filter(webhook -> webhook.getEvents().contains(event))
                    .toList();
            if (!interested.isEmpty() && settings.webhooksAvailable()) {
                Object current = data.get();
                interested.forEach(webhook -> queue(webhook, event, current));
            }
            return null;
        });
    }

    /** Mette in coda un messaggio nella transazione di chi chiama. */
    @Transactional
    WebhookDelivery queue(Webhook webhook, WebhookEvent event, Object data) {
        Instant now = clock.instant();
        String body = json.writeValueAsString(new WebhookMessage(UUID.randomUUID(), event.type(), now, data));
        return deliveries.save(new WebhookDelivery(webhook.getId(), event, body, now));
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int deliverDue() {
        Instant now = clock.instant();
        int tried = 0;
        // Chi non risponde si riprova al giro dopo: aspettarlo di nuovo fermerebbe gli altri.
        Set<UUID> silent = new HashSet<>();
        for (Object[] row : transactions.acrossTenants(() -> deliveries.due(now, Limit.of(BATCH)))) {
            UUID tenantId = (UUID) row[0];
            UUID deliveryId = (UUID) row[1];
            UUID webhookId = (UUID) row[2];
            if (silent.contains(webhookId)) {
                continue;
            }
            try {
                Optional<WebhookSenderServiceImpl.Outcome> outcome = deliver(tenantId, deliveryId);
                if (outcome.isPresent()) {
                    tried++;
                }
                outcome.filter(result -> !result.delivered() && result.code() == null)
                        .ifPresent(result -> silent.add(webhookId));
            } catch (RuntimeException e) {
                LOG.warn("Consegna del webhook {} interrotta", deliveryId, e);
            }
        }
        return tried;
    }

    private Optional<WebhookSenderServiceImpl.Outcome> deliver(UUID tenantId, UUID deliveryId) {
        boolean active = tenantStatus.isActive(tenantId);
        Optional<WebhookSenderServiceImpl.Message> message =
                transactions.inTenant(tenantId, () -> claim(deliveryId, active));
        if (message.isEmpty()) {
            return Optional.empty();
        }
        WebhookSenderServiceImpl.Outcome outcome = sender.send(message.get(), clock.instant());
        transactions.inTenant(tenantId, () -> {
            deliveries.lockById(deliveryId).ifPresent(delivery -> {
                if (outcome.delivered()) {
                    delivery.delivered(outcome.code(), clock.instant());
                } else {
                    delivery.failed(outcome.code(), outcome.error(), clock.instant());
                }
            });
            return null;
        });
        return Optional.of(outcome);
    }

    private Optional<WebhookSenderServiceImpl.Message> claim(UUID deliveryId, boolean tenantActive) {
        Instant now = clock.instant();
        Optional<WebhookDelivery> due = deliveries.lockById(deliveryId).filter(delivery -> delivery.isDue(now));
        if (due.isEmpty()) {
            return Optional.empty();
        }
        WebhookDelivery delivery = due.get();
        Optional<Webhook> webhook = webhooks.findById(delivery.getWebhookId());
        // La prova si manda anche a webhook spenti: serve proprio prima di accenderli.
        boolean test = delivery.getEvent() == WebhookEvent.PING;
        boolean open = test
                || settings.webhooksAvailable()
                        && webhook.filter(Webhook::isActive).isPresent();
        if (webhook.isEmpty() || !tenantActive || !open) {
            delivery.abandon("Webhook spento");
            return Optional.empty();
        }
        delivery.claim(now.plus(CLAIM));
        return Optional.of(new WebhookSenderServiceImpl.Message(
                webhook.get().getUrl(), webhook.get().getSecret(), delivery.getEvent(), delivery.getBody()));
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int purge() {
        Instant before = clock.instant().minus(KEEP);
        return transactions.acrossTenants(() -> deliveries.deleteOlderThan(before));
    }
}
