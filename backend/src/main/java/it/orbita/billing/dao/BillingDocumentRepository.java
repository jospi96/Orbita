package it.orbita.billing.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.model.DocumentType;
import it.orbita.billing.model.SdiStatus;

public interface BillingDocumentRepository extends JpaRepository<BillingDocument, UUID> {

    boolean existsBySourceKey(String sourceKey);

    boolean existsBySeriesId(UUID seriesId);

    Optional<BillingDocument> findBySourceKey(String sourceKey);

    List<BillingDocument> findByOrderIdOrderByCreatedAtAsc(UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from BillingDocument d where d.id = :id")
    Optional<BillingDocument> lockById(@Param("id") UUID id);

    /** Documenti filtrati per tipo, stato, periodo e testo (numero, ordine, cliente), dal piu' recente. */
    @Query("""
            select d from BillingDocument d
            where (:type is null or d.type = :type)
              and (:status is null or d.sdiStatus = :status)
              and d.issueDate between :from and :to
              and (:q is null
                   or lower(d.number) like :q
                   or lower(d.orderNumber) like :q
                   or lower(d.subject) like :q
                   or lower(d.recipient.name) like :q)
            order by d.createdAt desc
            """)
    Page<BillingDocument> search(
            @Param("type") @Nullable DocumentType type,
            @Param("status") @Nullable SdiStatus status,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("q") @Nullable String q,
            Pageable pageable);

    List<BillingDocument> findByIssueDateBetweenOrderByIssueDateAscCreatedAtAsc(LocalDate from, LocalDate to);

    /** Documenti da inviare o di cui chiedere l'esito: righe [tenant, documento]. Senza filtro sul tenant. */
    @Query("""
            select d.tenantId, d.id from BillingDocument d
            where d.sdiStatus = :status and d.sdiNextAt is not null and d.sdiNextAt <= :now
            order by d.sdiNextAt
            """)
    List<Object[]> due(@Param("status") SdiStatus status, @Param("now") Instant now, Limit limit);
}
