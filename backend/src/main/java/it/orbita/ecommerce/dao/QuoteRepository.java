package it.orbita.ecommerce.dao;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.ecommerce.entity.Quote;
import it.orbita.ecommerce.model.QuoteStatus;

public interface QuoteRepository extends JpaRepository<Quote, UUID> {

    Optional<Quote> findByToken(String token);

    /** Blocca il preventivo fino alla fine della transazione: due conferme insieme non devono fare due ordini. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quote q where q.token = :token")
    Optional<Quote> lockByToken(@Param("token") String token);

    /** Preventivo da modificare o mandare, bloccato come {@link #lockByToken}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quote q where q.id = :id")
    Optional<Quote> lockById(@Param("id") UUID id);

    /** Preventivi filtrati per stato e testo (numero, email, cognome); prima quelli con una proroga da valutare. */
    @Query("""
            select q from Quote q
            where (:status is null or q.status = :status)
              and (:text is null
                   or lower(q.number) like :text
                   or lower(q.customer.email) like :text
                   or lower(q.customer.lastName) like :text)
            order by case when q.extensionAskedAt is null then 1 else 0 end, q.issuedAt desc
            """)
    Page<Quote> search(
            @Param("status") @Nullable QuoteStatus status, @Param("text") @Nullable String text, Pageable pageable);
}
