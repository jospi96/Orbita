package it.orbita.integration.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.integration.dao.WebhookDeliveryRepository;
import it.orbita.integration.dao.WebhookRepository;
import it.orbita.integration.dto.WebhookDeliveryPageResponse;
import it.orbita.integration.dto.WebhookDeliveryResponse;
import it.orbita.integration.dto.WebhookRequest;
import it.orbita.integration.dto.WebhookResponse;
import it.orbita.integration.entity.Webhook;
import it.orbita.integration.entity.WebhookDelivery;
import it.orbita.integration.model.WebhookEvent;
import it.orbita.integration.service.WebhookService;
import it.orbita.integration.util.Secrets;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

@Service
@Transactional(readOnly = true)
class WebhookServiceImpl implements WebhookService {

    private static final int MAX_PAGE = 100;

    private final WebhookRepository webhooks;
    private final WebhookDeliveryRepository deliveries;
    private final WebhookTargetServiceImpl targets;
    private final WebhookDispatchServiceImpl dispatch;
    private final ActivityLog activities;
    private final Clock clock;

    WebhookServiceImpl(
            WebhookRepository webhooks,
            WebhookDeliveryRepository deliveries,
            WebhookTargetServiceImpl targets,
            WebhookDispatchServiceImpl dispatch,
            ActivityLog activities,
            Clock clock) {
        this.webhooks = webhooks;
        this.deliveries = deliveries;
        this.targets = targets;
        this.dispatch = dispatch;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public List<WebhookResponse> list() {
        return webhooks.findAllByOrderByCreatedAtAsc().stream()
                .map(webhook -> toResponse(webhook, false))
                .toList();
    }

    @Override
    @Transactional
    public WebhookResponse create(WebhookRequest request) {
        Webhook webhook = new Webhook(newSecret());
        write(webhook, request);
        webhooks.save(webhook);
        activities.record("WEBHOOK_CREATED", "Webhook verso " + webhook.getUrl() + " creato");
        return toResponse(webhook, true);
    }

    @Override
    @Transactional
    public WebhookResponse update(UUID id, WebhookRequest request) {
        Webhook webhook = find(id);
        write(webhook, request);
        activities.record("WEBHOOK_CHANGED", "Webhook verso " + webhook.getUrl() + " modificato");
        return toResponse(webhook, false);
    }

    private void write(Webhook webhook, WebhookRequest request) {
        String url = targets.require(request.url()).toString();
        webhook.update(url, Strings.trimToNull(request.description()), request.events(), request.active());
    }

    @Override
    @Transactional
    public WebhookResponse rotateSecret(UUID id) {
        Webhook webhook = find(id);
        webhook.changeSecret(newSecret());
        activities.record("WEBHOOK_CHANGED", "Segreto del webhook verso " + webhook.getUrl() + " cambiato");
        return toResponse(webhook, true);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Webhook webhook = find(id);
        webhooks.delete(webhook);
        activities.record("WEBHOOK_DELETED", "Webhook verso " + webhook.getUrl() + " eliminato");
    }

    @Override
    @Transactional
    public WebhookDeliveryResponse test(UUID id) {
        Webhook webhook = find(id);
        return toResponse(
                dispatch.queue(webhook, WebhookEvent.PING, Map.of("message", "Messaggio di prova da Orbita")));
    }

    @Override
    public WebhookDeliveryPageResponse deliveries(UUID id, int page, int size) {
        find(id);
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE));
        Page<WebhookDelivery> found = deliveries.findByWebhookIdOrderByCreatedAtDesc(id, pageable);
        return new WebhookDeliveryPageResponse(
                found.getContent().stream().map(WebhookServiceImpl::toResponse).toList(),
                found.getTotalElements(),
                pageable.getPageNumber(),
                pageable.getPageSize());
    }

    @Override
    @Transactional
    public WebhookDeliveryResponse retry(UUID deliveryId) {
        WebhookDelivery delivery = deliveries
                .lockById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Consegna", deliveryId));
        delivery.retry(clock.instant());
        return toResponse(delivery);
    }

    private Webhook find(UUID id) {
        return webhooks.findById(id).orElseThrow(() -> new ResourceNotFoundException("Webhook", id));
    }

    private static String newSecret() {
        return "whsec_" + Secrets.random(32);
    }

    private static WebhookResponse toResponse(Webhook webhook, boolean withSecret) {
        return new WebhookResponse(
                webhook.getId(),
                webhook.getUrl(),
                webhook.getDescription(),
                new TreeSet<>(webhook.getEvents()),
                webhook.isActive(),
                withSecret ? webhook.getSecret() : null);
    }

    private static WebhookDeliveryResponse toResponse(WebhookDelivery delivery) {
        return new WebhookDeliveryResponse(
                delivery.getId(),
                delivery.getEvent(),
                delivery.getBody(),
                delivery.getStatus(),
                delivery.getAttempts(),
                delivery.getCreatedAt(),
                delivery.getNextAttemptAt(),
                delivery.getDeliveredAt(),
                delivery.getResponseCode(),
                delivery.getError());
    }
}
