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
import it.orbita.ecommerce.model.OrderChannel;
import it.orbita.ecommerce.model.OrderStatus;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, UUID> {

    /** Come {@link ShopOrder#isToComplete()}. */
    String TO_COMPLETE = """
            o.gaps is not empty and o.marketplace.paidAt is not null
            and o.status not in (it.orbita.ecommerce.model.OrderStatus.CANCELLED,
                                 it.orbita.ecommerce.model.OrderStatus.REFUNDED)
            """;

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

    /** Ordine di un marketplace, bloccato come {@link #lockByToken}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.marketplace.code = :code and o.marketplace.orderId = :orderId")
    Optional<ShopOrder> lockByMarketplace(@Param("code") String code, @Param("orderId") String orderId);

    /** Marketplace con almeno un ordine: righe [codice, nome]. */
    @Query("""
            select o.marketplace.code, max(o.marketplace.name) from ShopOrder o
            where o.marketplace.code is not null
            group by o.marketplace.code
            order by max(o.marketplace.name)
            """)
    List<Object[]> marketplaces();

    @Query("select count(o) from ShopOrder o where o.marketplace.code = :code and " + TO_COMPLETE)
    long countToComplete(@Param("code") String code);

    /** Ordini filtrati per stato, origine e testo (numero, email, cognome), dal piu' recente. */
    @Query("""
            select o from ShopOrder o
            where (:status is null or o.status = :status)
              and (:q is null
                   or lower(o.number) like :q
                   or lower(o.customer.email) like :q
                   or lower(o.customer.lastName) like :q
                   or lower(o.marketplace.orderId) like :q)
              and (:channel is null or o.channel = :channel)
              and (:marketplace is null or o.marketplace.code = :marketplace)
              and (:toComplete = false or (""" + TO_COMPLETE + """
            )) order by o.placedAt desc
            """)
    Page<ShopOrder> search(
            @Param("status") @Nullable OrderStatus status,
            @Param("q") @Nullable String q,
            @Param("channel") @Nullable OrderChannel channel,
            @Param("marketplace") @Nullable String marketplace,
            @Param("toComplete") boolean toComplete,
            Pageable pageable);

    /** Ordini non annullati che hanno usato il codice. */
    long countByDiscountCodeAndStatusNot(String discountCode, OrderStatus status);

    /** Ordini non annullati di un cliente (per email) che hanno usato il codice. */
    long countByDiscountCodeAndCustomerEmailAndStatusNot(String discountCode, String email, OrderStatus status);

    /** Ordini consegnati (o spediti) nel periodo a cui non si e' ancora chiesta una recensione. */
    @Query("""
            select o.id from ShopOrder o
            where o.reviewRequestedAt is null
              and o.channel <> it.orbita.ecommerce.model.OrderChannel.MARKETPLACE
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
