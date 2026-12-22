package it.orbita.marketplace.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.marketplace.entity.ChannelSetup;

public interface ChannelSetupRepository extends JpaRepository<ChannelSetup, UUID> {

    Optional<ChannelSetup> findByCode(String code);

    /** Senza filtro sul tenant: e' l'indirizzo segreto a dire di quale azienda si tratta. */
    Optional<ChannelSetup> findByFeedToken(String feedToken);

    /** Canali da allineare: righe [tenant, canale]. Senza filtro sul tenant. */
    @Query("""
            select c.tenantId, c.id from ChannelSetup c
            where c.code in :codes and c.storefrontId is not null
              and (c.syncRequested = true or c.lastSyncAt is null or c.lastSyncAt < :before)
            order by c.id
            """)
    List<Object[]> due(@Param("codes") Collection<String> codes, @Param("before") Instant before);
}
