package it.orbita.customer.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.customer.entity.CustomerAccountToken;
import it.orbita.customer.model.AccountTokenPurpose;

public interface CustomerAccountTokenRepository extends JpaRepository<CustomerAccountToken, UUID> {

    Optional<CustomerAccountToken> findByTokenHash(String tokenHash);

    void deleteByAccountId(UUID accountId);

    void deleteByAccountIdAndPurpose(UUID accountId, AccountTokenPurpose purpose);

    long deleteByExpiresAtBefore(Instant limit);
}
