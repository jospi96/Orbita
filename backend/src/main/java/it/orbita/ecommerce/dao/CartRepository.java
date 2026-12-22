package it.orbita.ecommerce.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.ecommerce.entity.Cart;

public interface CartRepository extends JpaRepository<Cart, UUID> {

    Optional<Cart> findByToken(String token);

    /** Carrello non scaduto di un account, il piu' recente. */
    Optional<Cart> findFirstByAccountIdAndStorefrontIdAndExpiresAtAfterOrderByExpiresAtDesc(
            UUID accountId, UUID storefrontId, Instant now);

    /** Carrelli pieni di chi si puo' avvisare, con la scadenza nel periodo. */
    @Query("""
            select c.id from Cart c
            where c.expiresAt >= :from and c.expiresAt <= :to
              and c.lines is not empty
              and (c.accountId is not null or c.remindersAllowed = true)
            order by c.expiresAt
            """)
    List<UUID> idle(@Param("from") Instant from, @Param("to") Instant to, Limit limit);

    long deleteByExpiresAtBefore(Instant limit);
}
