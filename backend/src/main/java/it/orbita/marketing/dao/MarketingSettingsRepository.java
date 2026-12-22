package it.orbita.marketing.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import it.orbita.marketing.entity.MarketingSettings;

public interface MarketingSettingsRepository extends JpaRepository<MarketingSettings, UUID> {

    Optional<MarketingSettings> findFirstByOrderByCreatedAtAsc();

    /** Aziende che ricordano i carrelli abbandonati. Senza filtro sul tenant. */
    @Query("select s.tenantId from MarketingSettings s where s.cartRecoveryEnabled = true")
    List<UUID> tenantsWithCartRecovery();
}
