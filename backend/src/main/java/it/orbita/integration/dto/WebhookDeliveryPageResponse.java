package it.orbita.integration.dto;

import java.util.List;

public record WebhookDeliveryPageResponse(List<WebhookDeliveryResponse> items, long total, int page, int size) {}
