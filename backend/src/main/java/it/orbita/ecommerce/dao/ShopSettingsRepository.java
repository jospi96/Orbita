package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.ecommerce.entity.ShopSettings;

public interface ShopSettingsRepository extends JpaRepository<ShopSettings, UUID> {

    Optional<ShopSettings> findFirstByOrderByCreatedAtAsc();

    /** Aziende che invitano a recensire: righe [tenant, giorni]. Senza filtro sul tenant. */
    @Query("""
            select s.tenantId, s.reviewRequestDays from ShopSettings s
            where s.reviewsEnabled = true and s.reviewRequestDays is not null
            """)
    List<Object[]> reviewRequests();

    // La riga resta bloccata fino a fine transazione: due ordini insieme aspettano invece di prendere lo
    // stesso numero. "versioned" fa fallire chi salvasse le impostazioni lette prima.

    @Modifying(flushAutomatically = true)
    @Query("update versioned ShopSettings s set s.orderCounter = s.orderCounter + 1 where s.tenantId = :tenantId")
    int raiseOrderCounter(@Param("tenantId") UUID tenantId);

    @Query("select s.orderCounter from ShopSettings s where s.tenantId = :tenantId")
    long orderCounter(@Param("tenantId") UUID tenantId);

    @Modifying(flushAutomatically = true)
    @Query("update versioned ShopSettings s set s.returnCounter = s.returnCounter + 1 where s.tenantId = :tenantId")
    int raiseReturnCounter(@Param("tenantId") UUID tenantId);

    @Query("select s.returnCounter from ShopSettings s where s.tenantId = :tenantId")
    long returnCounter(@Param("tenantId") UUID tenantId);

    @Modifying(flushAutomatically = true)
    @Query("update versioned ShopSettings s set s.quoteCounter = s.quoteCounter + 1 where s.tenantId = :tenantId")
    int raiseQuoteCounter(@Param("tenantId") UUID tenantId);

    @Query("select s.quoteCounter from ShopSettings s where s.tenantId = :tenantId")
    long quoteCounter(@Param("tenantId") UUID tenantId);
}
