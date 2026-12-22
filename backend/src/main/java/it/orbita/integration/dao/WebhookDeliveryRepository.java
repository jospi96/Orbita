package it.orbita.integration.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.integration.entity.WebhookDelivery;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, UUID> {

    Page<WebhookDelivery> findByWebhookIdOrderByCreatedAtDesc(UUID webhookId, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from WebhookDelivery d where d.id = :id")
    Optional<WebhookDelivery> lockById(@Param("id") UUID id);

    /** Consegne da fare adesso: righe [tenant, consegna, webhook]. Senza filtro sul tenant. */
    @Query("""
            select d.tenantId, d.id, d.webhookId from WebhookDelivery d
            where d.status = it.orbita.integration.model.DeliveryStatus.PENDING and d.nextAttemptAt <= :now
            order by d.nextAttemptAt
            """)
    List<Object[]> due(@Param("now") Instant now, Limit limit);

    @Modifying
    @Query("delete from WebhookDelivery d where d.createdAt < :before")
    int deleteOlderThan(@Param("before") Instant before);
}
