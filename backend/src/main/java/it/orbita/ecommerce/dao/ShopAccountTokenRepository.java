package it.orbita.ecommerce.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.ShopAccountToken;
import it.orbita.ecommerce.model.AccountTokenPurpose;

public interface ShopAccountTokenRepository extends JpaRepository<ShopAccountToken, UUID> {

    Optional<ShopAccountToken> findByTokenHash(String tokenHash);

    void deleteByAccountId(UUID accountId);

    void deleteByAccountIdAndPurpose(UUID accountId, AccountTokenPurpose purpose);

    long deleteByExpiresAtBefore(Instant limit);
}
