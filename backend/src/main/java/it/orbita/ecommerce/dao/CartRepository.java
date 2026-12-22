package it.orbita.ecommerce.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.Cart;

public interface CartRepository extends JpaRepository<Cart, UUID> {

    Optional<Cart> findByToken(String token);

    /** Carrello non scaduto di un account, il piu' recente. */
    Optional<Cart> findFirstByAccountIdAndStorefrontIdAndExpiresAtAfterOrderByExpiresAtDesc(
            UUID accountId, UUID storefrontId, Instant now);

    long deleteByExpiresAtBefore(Instant limit);
}
