package it.orbita.ecommerce.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;

/** Quello che di un ordine si decide all'acquisto e non cambia piu': numero, insegna, consegna e pagamento scelti. */
@MappedSuperclass
abstract class PlacedOrder extends TenantScopedEntity {

    @Column(nullable = false, length = 20, updatable = false)
    private String number;

    /** Segreto del link con cui l'ospite segue il suo ordine. */
    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String token;

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(nullable = false, length = 2, updatable = false)
    private String language;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    @Column(name = "customer_note", length = 1000)
    private @Nullable String customerNote;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_method", nullable = false, length = 20)
    private DeliveryMethod deliveryMethod;

    @Column(name = "shipping_rate_name", length = 100)
    private @Nullable String shippingRateName;

    @Column(name = "pickup_point_id")
    private @Nullable UUID pickupPointId;

    @Column(name = "pickup_point_name", length = 100)
    private @Nullable String pickupPointName;

    /** Spedizioni in cui parte la merce: piu' di una se l'ordine e' diviso tra magazzini. */
    @Column(nullable = false)
    private int shipments;

    @Column(name = "payment_method", nullable = false, length = 60)
    private String paymentMethod;

    /** Numero, link segreto, insegna, valuta e lingua dell'ordine. */
    public record OrderHeader(
            String number, String token, UUID storefrontId, String currency, String language, Instant placedAt) {}

    /** Consegna scelta al checkout. */
    public record OrderDelivery(
            DeliveryMethod method,
            @Nullable OrderAddress address,
            @Nullable String rateName,
            @Nullable UUID pickupPointId,
            @Nullable String pickupPointName,
            int shipments) {}

    protected PlacedOrder() {}

    PlacedOrder(OrderHeader header, @Nullable String customerNote, OrderDelivery delivery, String paymentMethod) {
        this.number = header.number();
        this.token = header.token();
        this.storefrontId = header.storefrontId();
        this.language = header.language();
        this.placedAt = header.placedAt();
        this.customerNote = customerNote;
        this.deliveryMethod = delivery.method();
        this.shippingRateName = delivery.rateName();
        this.pickupPointId = delivery.pickupPointId();
        this.pickupPointName = delivery.pickupPointName();
        this.shipments = delivery.shipments();
        this.paymentMethod = paymentMethod;
    }

    public String getNumber() {
        return number;
    }

    public String getToken() {
        return token;
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public String getLanguage() {
        return language;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public @Nullable String getCustomerNote() {
        return customerNote;
    }

    public DeliveryMethod getDeliveryMethod() {
        return deliveryMethod;
    }

    public @Nullable String getShippingRateName() {
        return shippingRateName;
    }

    public @Nullable UUID getPickupPointId() {
        return pickupPointId;
    }

    public @Nullable String getPickupPointName() {
        return pickupPointName;
    }

    public int getShipments() {
        return shipments;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    void requireDelivery(DeliveryMethod expected, String message) {
        if (getDeliveryMethod() != expected) {
            throw new InvalidStateException(EcommerceErrorCode.ORDER_STATE, message);
        }
    }
}
