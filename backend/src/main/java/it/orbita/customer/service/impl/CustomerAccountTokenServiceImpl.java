package it.orbita.customer.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.customer.dao.CustomerAccountRepository;
import it.orbita.customer.dao.CustomerAccountTokenRepository;
import it.orbita.customer.entity.CustomerAccount;
import it.orbita.customer.entity.CustomerAccountToken;
import it.orbita.customer.model.AccountTokenPurpose;

/** Sessioni e link una tantum degli account cliente. Il segreto esce una volta sola, qui resta l'hash. */
@Service
class CustomerAccountTokenServiceImpl {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<AccountTokenPurpose, Duration> LIFETIME = Map.of(
            AccountTokenPurpose.SESSION, Duration.ofDays(30),
            AccountTokenPurpose.VERIFY_EMAIL, Duration.ofDays(3),
            AccountTokenPurpose.RESET_PASSWORD, Duration.ofHours(1));

    private final CustomerAccountTokenRepository tokens;
    private final CustomerAccountRepository accounts;
    private final Clock clock;

    CustomerAccountTokenServiceImpl(
            CustomerAccountTokenRepository tokens, CustomerAccountRepository accounts, Clock clock) {
        this.tokens = tokens;
        this.accounts = accounts;
        this.clock = clock;
    }

    record Issued(String secret, Instant expiresAt) {}

    /** I link una tantum sostituiscono quelli mandati prima; le sessioni si sommano (piu' dispositivi). */
    Issued issue(CustomerAccount account, AccountTokenPurpose purpose) {
        if (purpose != AccountTokenPurpose.SESSION) {
            tokens.deleteByAccountIdAndPurpose(account.getId(), purpose);
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = clock.instant().plus(LIFETIME.get(purpose));
        tokens.save(new CustomerAccountToken(account.getId(), purpose, hash(secret), expiresAt));
        return new Issued(secret, expiresAt);
    }

    Optional<CustomerAccount> account(@Nullable String session) {
        return find(session, AccountTokenPurpose.SESSION).flatMap(token -> accounts.findById(token.getAccountId()));
    }

    /** Usa un link: vale una volta sola. */
    Optional<CustomerAccount> consume(String secret, AccountTokenPurpose purpose) {
        return find(secret, purpose).flatMap(token -> {
            tokens.delete(token);
            return accounts.findById(token.getAccountId());
        });
    }

    void close(@Nullable String session) {
        find(session, AccountTokenPurpose.SESSION).ifPresent(tokens::delete);
    }

    void closeAll(CustomerAccount account) {
        tokens.deleteByAccountId(account.getId());
    }

    long deleteExpired() {
        return tokens.deleteByExpiresAtBefore(clock.instant());
    }

    private Optional<CustomerAccountToken> find(@Nullable String secret, AccountTokenPurpose purpose) {
        return secret == null || secret.isBlank()
                ? Optional.empty()
                : tokens.findByTokenHash(hash(secret)).filter(token -> token.isValid(purpose, clock.instant()));
    }

    private static String hash(String secret) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
