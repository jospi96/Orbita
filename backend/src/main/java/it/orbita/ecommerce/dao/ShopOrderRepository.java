package it.orbita.ecommerce.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.model.OrderStatus;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, UUID> {

    Optional<ShopOrder> findByToken(String token);

    /** Ordini filtrati per stato e testo (numero, email, cognome), dal piu' recente. */
    @Query("""
            select o from ShopOrder o
            where (:status is null or o.status = :status)
              and (:q is null
                   or lower(o.number) like :q
                   or lower(o.customer.email) like :q
                   or lower(o.customer.lastName) like :q)
            order by o.placedAt desc
            """)
    Page<ShopOrder> search(
            @Param("status") @Nullable OrderStatus status, @Param("q") @Nullable String q, Pageable pageable);

    /** Ordini in attesa di pagamento oltre la scadenza: righe [tenant, ordine]. Senza filtro sul tenant. */
    @Query("""
            select o.tenantId, o.id from ShopOrder o
            where o.status = it.orbita.ecommerce.model.OrderStatus.PENDING_PAYMENT
              and o.paymentDueAt is not null
              and o.paymentDueAt < :now
            """)
    List<Object[]> overdue(@Param("now") Instant now);
}
