package it.orbita.integration.entity;

import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.integration.model.WebhookEvent;
import it.orbita.shared.entity.TenantScopedEntity;

/** Indirizzo di un altro programma da avvisare, con gli eventi che gli interessano. */
@Entity
@Table(name = "integration_webhook")
public class Webhook extends TenantScopedEntity {

    @Column(nullable = false, length = 500)
    private String url;

    @Column(length = 200)
    private @Nullable String description;

    @Column(nullable = false, length = 80)
    private String secret;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "integration_webhook_event", joinColumns = @JoinColumn(name = "webhook_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "event", nullable = false, length = 30)
    private Set<WebhookEvent> events = EnumSet.noneOf(WebhookEvent.class);

    @Column(nullable = false)
    private boolean active = true;

    protected Webhook() {}

    public Webhook(String secret) {
        this.secret = secret;
    }

    public void update(String url, @Nullable String description, Set<WebhookEvent> events, boolean active) {
        this.url = url;
        this.description = description;
        this.events.retainAll(events);
        this.events.addAll(events);
        this.active = active;
    }

    public void changeSecret(String secret) {
        this.secret = secret;
    }

    public String getUrl() {
        return url;
    }

    public @Nullable String getDescription() {
        return description;
    }

    public String getSecret() {
        return secret;
    }

    public Set<WebhookEvent> getEvents() {
        return Set.copyOf(events);
    }

    public boolean isActive() {
        return active;
    }
}
