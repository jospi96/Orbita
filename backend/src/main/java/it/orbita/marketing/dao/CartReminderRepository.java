package it.orbita.marketing.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.marketing.entity.CartReminder;

public interface CartReminderRepository extends JpaRepository<CartReminder, UUID> {

    List<CartReminder> findByCartIdAndCartChangedAt(UUID cartId, Instant cartChangedAt);

    boolean existsByEmailAndSentAtAfter(String email, Instant since);

    /** Ultimo promemoria del carrello non ancora legato a un ordine. */
    Optional<CartReminder> findFirstByCartIdAndOrderIdIsNullAndSentAtAfterOrderBySentAtDesc(UUID cartId, Instant since);

    List<CartReminder> findByOrderId(UUID orderId);

    Page<CartReminder> findAllByOrderBySentAtDesc(Pageable pageable);

    /** Promemoria, carrelli diversi, ordini recuperati e loro totale da una data. */
    @Query("""
            select count(r), count(distinct r.cartId), count(r.orderId), coalesce(sum(r.orderTotal), 0)
            from CartReminder r
            where r.sentAt >= :since
            """)
    List<Object[]> summary(@Param("since") Instant since);

    void deleteByEmail(String email);
}
