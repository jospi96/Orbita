package it.orbita.marketing.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.marketing.entity.Campaign;

public interface CampaignRepository extends JpaRepository<Campaign, UUID> {

    List<Campaign> findAllByOrderByCreatedAtDesc(Limit limit);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Campaign c where c.id = :id")
    Optional<Campaign> lockById(@Param("id") UUID id);

    /** Newsletter da mandare o a meta' dell'invio: righe [tenant, newsletter]. Senza filtro sul tenant. */
    @Query("""
            select c.tenantId, c.id from Campaign c
            where c.status = it.orbita.marketing.model.CampaignStatus.SENDING
               or (c.status = it.orbita.marketing.model.CampaignStatus.SCHEDULED and c.scheduledAt <= :now)
            order by c.scheduledAt
            """)
    List<Object[]> due(@Param("now") Instant now);
}
