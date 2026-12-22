package it.orbita.customer.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.customer.model.AccountTokenPurpose;
import it.orbita.shared.entity.TenantScopedEntity;

/** Sessione o link una tantum di un account cliente. Nel database c'e' solo l'hash del segreto. */
@Entity
@Table(name = "shop_account_token")
public class CustomerAccountToken extends TenantScopedEntity {

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private AccountTokenPurpose purpose;

    @Column(name = "token_hash", nullable = false, length = 64, updatable = false)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected CustomerAccountToken() {}

    public CustomerAccountToken(UUID accountId, AccountTokenPurpose purpose, String tokenHash, Instant expiresAt) {
        this.accountId = accountId;
        this.purpose = purpose;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean isValid(AccountTokenPurpose wanted, Instant now) {
        return purpose == wanted && expiresAt.isAfter(now);
    }

    public UUID getAccountId() {
        return accountId;
    }
}
