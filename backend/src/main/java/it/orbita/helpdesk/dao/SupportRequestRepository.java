package it.orbita.helpdesk.dao;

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

import it.orbita.helpdesk.entity.SupportRequest;
import it.orbita.helpdesk.model.SupportStatus;

public interface SupportRequestRepository extends JpaRepository<SupportRequest, UUID> {

    List<SupportRequest> findByAccountIdOrderByLastMessageAtDesc(UUID accountId, Limit limit);

    /** Bloccata: due messaggi insieme non devono prendere lo stesso posto nella conversazione. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from SupportRequest r where r.id = :id")
    Optional<SupportRequest> lockById(@Param("id") UUID id);

    @Query("""
            select r from SupportRequest r
            where (:status is null or r.status = :status)
            order by r.lastMessageAt desc
            """)
    Page<SupportRequest> search(@Param("status") @Nullable SupportStatus status, Pageable pageable);

    long countByStatus(SupportStatus status);
}
