package it.orbita.ecommerce.dao;

import java.time.Instant;
import java.util.Collection;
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

import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.model.OrderStatus;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, UUID> {

    Optional<ShopOrder> findByToken(String token);

    /** Blocca l'ordine fino alla fine della transazione: il ritorno del cliente e il webhook possono arrivare insieme. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.token = :token")
    Optional<ShopOrder> lockByToken(@Param("token") String token);

    /** Ordine da rimborsare, bloccato come {@link #lockByToken}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> lockById(@Param("id") UUID id);

    List<ShopOrder> findByStatusInOrderByPlacedAtAsc(Collection<OrderStatus> statuses);

    /** Ordini incassati nel periodo ({@code to} escluso) e non annullati, dal primo. */
    @Query("""
            select o from ShopOrder o
            where o.paidAt >= :from and o.paidAt < :to
              and o.status <> it.orbita.ecommerce.model.OrderStatus.CANCELLED
            order by o.paidAt
            """)
    List<ShopOrder> paidBetween(@Param("from") Instant from, @Param("to") Instant to);

    Optional<ShopOrder> findByNumber(String number);

    boolean existsByCustomStatusId(UUID customStatusId);

    /** Ordini di un account; con l'email (se e' verificata) anche quelli fatti da ospite. */
    @Query("""
            select o from ShopOrder o
            where o.accountId = :accountId or (:email is not null and o.customer.email = :email)
            order by o.placedAt desc
            """)
    List<ShopOrder> ofAccount(@Param("accountId") UUID accountId, @Param("email") @Nullable String email, Limit limit);

    /** Ordine di un pagamento online, bloccato come {@link #lockByToken}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ShopOrder> findByPaymentMethodAndPaymentReference(String paymentMethod, String paymentReference);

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

    /** Ordini non annullati che hanno usato il codice. */
    long countByDiscountCodeAndStatusNot(String discountCode, OrderStatus status);

    /** Ordini non annullati di un cliente (per email) che hanno usato il codice. */
    long countByDiscountCodeAndCustomerEmailAndStatusNot(String discountCode, String email, OrderStatus status);

    /** Ordini consegnati (o spediti) nel periodo a cui non si e' ancora chiesta una recensione. */
    @Query("""
            select o.id from ShopOrder o
            where o.reviewRequestedAt is null
              and o.status in (it.orbita.ecommerce.model.OrderStatus.SHIPPED,
                               it.orbita.ecommerce.model.OrderStatus.DELIVERED)
              and coalesce(o.deliveredAt, o.shippedAt) >= :from
              and coalesce(o.deliveredAt, o.shippedAt) <= :to
            order by o.placedAt
            """)
    List<UUID> toReview(@Param("from") Instant from, @Param("to") Instant to, Limit limit);

    /** Ordini in attesa di pagamento oltre la scadenza: righe [tenant, ordine]. Senza filtro sul tenant. */
    @Query("""
            select o.tenantId, o.id from ShopOrder o
            where o.status = it.orbita.ecommerce.model.OrderStatus.PENDING_PAYMENT
              and o.paymentDueAt is not null
              and o.paymentDueAt < :now
            """)
    List<Object[]> overdue(@Param("now") Instant now);
}
