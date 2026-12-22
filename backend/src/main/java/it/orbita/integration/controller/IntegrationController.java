package it.orbita.integration.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.integration.dto.ApiKeyCreatedResponse;
import it.orbita.integration.dto.ApiKeyRequest;
import it.orbita.integration.dto.ApiKeyResponse;
import it.orbita.integration.dto.IntegrationSettingsDto;
import it.orbita.integration.dto.WebhookDeliveryPageResponse;
import it.orbita.integration.dto.WebhookDeliveryResponse;
import it.orbita.integration.dto.WebhookRequest;
import it.orbita.integration.dto.WebhookResponse;
import it.orbita.integration.service.ApiKeyService;
import it.orbita.integration.service.IntegrationSettingsService;
import it.orbita.integration.service.WebhookService;
import it.orbita.shared.web.ApiPaths;

/** Chiavi dell'API pubblica e webhook dell'azienda. */
@RestController
@RequestMapping(ApiPaths.INTEGRATIONS)
@Tag(name = "Integrazioni")
@PreAuthorize("hasAuthority('INTEGRATIONS_MANAGE')")
class IntegrationController {

    private final IntegrationSettingsService settings;
    private final ApiKeyService keys;
    private final WebhookService webhooks;

    IntegrationController(IntegrationSettingsService settings, ApiKeyService keys, WebhookService webhooks) {
        this.settings = settings;
        this.keys = keys;
        this.webhooks = webhooks;
    }

    @GetMapping("/settings")
    @Operation(summary = "Dice se API pubblica e webhook sono accesi")
    IntegrationSettingsDto settings() {
        return settings.get();
    }

    @PutMapping("/settings")
    @Operation(summary = "Accende o spegne API pubblica e webhook")
    IntegrationSettingsDto updateSettings(@Valid @RequestBody IntegrationSettingsDto request) {
        return settings.update(request);
    }

    @GetMapping("/api-keys")
    @Operation(summary = "Chiavi dell'API, senza il loro segreto")
    List<ApiKeyResponse> apiKeys() {
        return keys.list();
    }

    @PostMapping("/api-keys")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una chiave: il segreto si vede solo in questa risposta")
    ApiKeyCreatedResponse createApiKey(@Valid @RequestBody ApiKeyRequest request) {
        return keys.create(request);
    }

    @PostMapping("/api-keys/{id}/revoke")
    @Operation(summary = "Revoca una chiave, che smette subito di funzionare")
    ApiKeyResponse revokeApiKey(@PathVariable UUID id) {
        return keys.revoke(id);
    }

    @GetMapping("/webhooks")
    @Operation(summary = "Webhook configurati")
    List<WebhookResponse> webhooks() {
        return webhooks.list();
    }

    @PostMapping("/webhooks")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un webhook: il segreto delle firme si vede solo in questa risposta")
    WebhookResponse createWebhook(@Valid @RequestBody WebhookRequest request) {
        return webhooks.create(request);
    }

    @PutMapping("/webhooks/{id}")
    @Operation(summary = "Modifica un webhook")
    WebhookResponse updateWebhook(@PathVariable UUID id, @Valid @RequestBody WebhookRequest request) {
        return webhooks.update(id, request);
    }

    @DeleteMapping("/webhooks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un webhook e le sue consegne")
    void deleteWebhook(@PathVariable UUID id) {
        webhooks.delete(id);
    }

    @PostMapping("/webhooks/{id}/secret")
    @Operation(summary = "Cambia il segreto delle firme")
    WebhookResponse rotateWebhookSecret(@PathVariable UUID id) {
        return webhooks.rotateSecret(id);
    }

    @PostMapping("/webhooks/{id}/test")
    @Operation(summary = "Manda un messaggio di prova")
    WebhookDeliveryResponse testWebhook(@PathVariable UUID id) {
        return webhooks.test(id);
    }

    @GetMapping("/webhooks/{id}/deliveries")
    @Operation(summary = "Consegne di un webhook, dalla piu' recente")
    WebhookDeliveryPageResponse webhookDeliveries(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return webhooks.deliveries(id, page, size);
    }

    @PostMapping("/deliveries/{id}/retry")
    @Operation(summary = "Rimanda un messaggio")
    WebhookDeliveryResponse retryDelivery(@PathVariable UUID id) {
        return webhooks.retry(id);
    }
}
