package it.orbita.integration.entity;

import java.time.Instant;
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

import it.orbita.integration.model.ApiScope;
import it.orbita.shared.entity.TenantScopedEntity;

/** Chiave dell'API pubblica. Se ne conserva solo l'impronta: chi legge il database non puo' usarla. */
@Entity
@Table(name = "integration_api_key")
public class ApiKey extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    /** Inizio della chiave, per riconoscerla nell'elenco. */
    @Column(nullable = false, length = 20, updatable = false)
    private String prefix;

    @Column(name = "key_hash", nullable = false, length = 64, unique = true, updatable = false)
    private String keyHash;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "integration_api_key_scope", joinColumns = @JoinColumn(name = "api_key_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    private Set<ApiScope> scopes = EnumSet.noneOf(ApiScope.class);

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "expires_at")
    private @Nullable Instant expiresAt;

    @Column(name = "last_used_at")
    private @Nullable Instant lastUsedAt;

    protected ApiKey() {}

    public ApiKey(String name, String prefix, String keyHash, Set<ApiScope> scopes, @Nullable Instant expiresAt) {
        this.name = name;
        this.prefix = prefix;
        this.keyHash = keyHash;
        this.scopes.addAll(scopes);
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(Instant now) {
        return active && (expiresAt == null || expiresAt.isAfter(now));
    }

    /** Non si riattiva: al suo posto se ne crea una nuova. */
    public void revoke() {
        this.active = false;
    }

    public String getName() {
        return name;
    }

    public String getPrefix() {
        return prefix;
    }

    public Set<ApiScope> getScopes() {
        return Set.copyOf(scopes);
    }

    public boolean isActive() {
        return active;
    }

    public @Nullable Instant getExpiresAt() {
        return expiresAt;
    }

    public @Nullable Instant getLastUsedAt() {
        return lastUsedAt;
    }
}
