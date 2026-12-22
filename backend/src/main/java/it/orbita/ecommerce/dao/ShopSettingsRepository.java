package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import it.orbita.ecommerce.entity.ShopSettings;

public interface ShopSettingsRepository extends JpaRepository<ShopSettings, UUID> {

    Optional<ShopSettings> findFirstByOrderByCreatedAtAsc();

    /** Aziende che invitano a recensire: righe [tenant, giorni]. Senza filtro sul tenant. */
    @Query("""
            select s.tenantId, s.reviewRequestDays from ShopSettings s
            where s.reviewsEnabled = true and s.reviewRequestDays is not null
            """)
    List<Object[]> reviewRequests();
}
