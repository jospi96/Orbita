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

    /** Richieste dell'account e quelle aperte da ospite con la stessa email, nulla se non e' verificata. */
    @Query("""
            select r from SupportRequest r
            where r.accountId = :accountId or (r.accountId is null and r.customerEmail = :verifiedEmail)
            order by r.lastMessageAt desc
            """)
    List<SupportRequest> ofCustomer(
            @Param("accountId") UUID accountId, @Param("verifiedEmail") @Nullable String verifiedEmail, Limit limit);

    Optional<SupportRequest> findByLinkToken(String linkToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from SupportRequest r where r.linkToken = :linkToken")
    Optional<SupportRequest> lockByLinkToken(@Param("linkToken") String linkToken);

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
