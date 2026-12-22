package it.orbita.integration.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.integration.dao.ApiKeyRepository;
import it.orbita.integration.dto.ApiAccess;
import it.orbita.integration.dto.ApiKeyCreatedResponse;
import it.orbita.integration.dto.ApiKeyRequest;
import it.orbita.integration.dto.ApiKeyResponse;
import it.orbita.integration.entity.ApiKey;
import it.orbita.integration.exception.IntegrationErrorCode;
import it.orbita.integration.service.ApiKeyService;
import it.orbita.integration.util.Secrets;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;

/** Chiavi casuali a 256 bit: si mostrano una volta sola e poi si riconoscono dall'impronta. */
@Service
@Transactional(readOnly = true)
class ApiKeyServiceImpl implements ApiKeyService {

    private static final String KEY_START = "orb_";
    private static final int VISIBLE = 10;
    /** L'ultimo uso si aggiorna al massimo ogni tanto, per non scrivere a ogni chiamata. */
    private static final Duration USED_PRECISION = Duration.ofMinutes(5);

    private final ApiKeyRepository keys;
    private final IntegrationSettingsServiceImpl settings;
    private final TenantTransactions transactions;
    private final TenantStatus tenantStatus;
    private final ActivityLog activities;
    private final Clock clock;

    ApiKeyServiceImpl(
            ApiKeyRepository keys,
            IntegrationSettingsServiceImpl settings,
            TenantTransactions transactions,
            TenantStatus tenantStatus,
            ActivityLog activities,
            Clock clock) {
        this.keys = keys;
        this.settings = settings;
        this.transactions = transactions;
        this.tenantStatus = tenantStatus;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public List<ApiKeyResponse> list() {
        return keys.findAllByOrderByActiveDescCreatedAtDesc().stream()
                .map(ApiKeyServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ApiKeyCreatedResponse create(ApiKeyRequest request) {
        if (request.expiresAt() != null && !request.expiresAt().isAfter(clock.instant())) {
            throw new BusinessRuleException(IntegrationErrorCode.INVALID_KEY, "La scadenza deve essere nel futuro");
        }
        String secret = KEY_START + Secrets.random(32);
        ApiKey key = keys.save(new ApiKey(
                request.name().trim(),
                secret.substring(0, VISIBLE),
                Secrets.sha256(secret),
                request.scopes(),
                request.expiresAt()));
        activities.record("API_KEY_CREATED", "Chiave API \"" + key.getName() + "\" creata");
        return new ApiKeyCreatedResponse(toResponse(key), secret);
    }

    @Override
    @Transactional
    public ApiKeyResponse revoke(UUID id) {
        ApiKey key = keys.findById(id).orElseThrow(() -> new ResourceNotFoundException("Chiave API", id));
        key.revoke();
        activities.record("API_KEY_REVOKED", "Chiave API \"" + key.getName() + "\" revocata");
        return toResponse(key);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<ApiAccess> authenticate(String secret) {
        if (!secret.startsWith(KEY_START)) {
            return Optional.empty();
        }
        String hash = Secrets.sha256(secret);
        Instant now = clock.instant();
        Optional<ApiAccess> found = transactions.acrossTenants(() -> keys.findByKeyHash(hash)
                .filter(key -> key.isUsable(now))
                .map(key -> new ApiAccess(key.getTenantId(), key.getId(), key.getName(), key.getScopes())));
        found.ifPresent(access -> requireOpen(access, now));
        return found;
    }

    private void requireOpen(ApiAccess access, Instant now) {
        if (!tenantStatus.isActive(access.tenantId())) {
            throw new OrbitaException(CommonErrorCode.TENANT_SUSPENDED, "L'azienda e' sospesa");
        }
        transactions.inTenant(access.tenantId(), () -> {
            if (!settings.apiAvailable()) {
                throw new OrbitaException(IntegrationErrorCode.API_DISABLED, "L'azienda non ha attivato l'API");
            }
            keys.findById(access.keyId())
                    .filter(key -> key.getLastUsedAt() == null
                            || key.getLastUsedAt().plus(USED_PRECISION).isBefore(now))
                    .ifPresent(key -> keys.used(key.getId(), now));
            return null;
        });
    }

    private static ApiKeyResponse toResponse(ApiKey key) {
        return new ApiKeyResponse(
                key.getId(),
                key.getName(),
                key.getPrefix(),
                new TreeSet<>(key.getScopes()),
                key.isActive(),
                key.getCreatedAt(),
                key.getExpiresAt(),
                key.getLastUsedAt());
    }
}
