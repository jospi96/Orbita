package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dao.CustomOrderStatusRepository;
import it.orbita.ecommerce.dao.PickupPointRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.InvoiceResponse;
import it.orbita.ecommerce.dto.MarketplaceInfo;
import it.orbita.ecommerce.dto.OrderLineResponse;
import it.orbita.ecommerce.dto.OrderParcelResponse;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.OrderSummaryResponse;
import it.orbita.ecommerce.entity.CustomOrderStatus;
import it.orbita.ecommerce.entity.InvoiceDetails;
import it.orbita.ecommerce.entity.MarketplaceOrigin;
import it.orbita.ecommerce.entity.OrderAddress;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.PickupPoint;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.model.OrderChannel;
import it.orbita.ecommerce.payment.PaymentMethod;

/** Trasforma gli ordini nelle risposte delle API, per il cliente e per il back office. */
@Service
class OrderViewServiceImpl {

    private final PickupPointRepository pickupPoints;
    private final CustomOrderStatusRepository statuses;
    private final ShopSettingsRepository settings;
    private final Clock clock;
    private final Map<String, PaymentMethod> paymentMethods;

    OrderViewServiceImpl(
            PickupPointRepository pickupPoints,
            CustomOrderStatusRepository statuses,
            ShopSettingsRepository settings,
            Clock clock,
            List<PaymentMethod> paymentMethods) {
        this.settings = settings;
        this.clock = clock;
        this.statuses = statuses;
        this.pickupPoints = pickupPoints;
        this.paymentMethods =
                paymentMethods.stream().collect(Collectors.toMap(PaymentMethod::code, Function.identity()));
    }

    OrderResponse toResponse(ShopOrder order) {
        return toResponse(order, Map.of());
    }

    /** {@code paymentAction}: i dati per pagare online, restituiti solo quando l'ordine nasce. */
    OrderResponse toResponse(ShopOrder order, Map<String, String> paymentAction) {
        OrderTotals totals = order.getTotals();
        String pickupAddress = order.getPickupPointId() == null
                ? null
                : pickupPoints
                        .findById(order.getPickupPointId())
                        .map(PickupPoint::getAddress)
                        .orElse(null);
        return new OrderResponse(
                order.getId(),
                order.getNumber(),
                order.getToken(),
                order.getStatus(),
                order.getPlacedAt(),
                order.getCurrency(),
                order.getCustomer().getEmail(),
                order.getCustomer().getFirstName(),
                order.getCustomer().getLastName(),
                order.getCustomer().getPhone(),
                order.getCustomerNote(),
                order.getDeliveryMethod(),
                address(order.getShippingAddress()),
                order.getShippingRateName(),
                order.getPickupPointName(),
                pickupAddress,
                order.getShipments(),
                order.getPaymentMethod(),
                paymentName(order),
                order.getPaymentDueAt(),
                order.getPaidAt(),
                order.getCancelledAt(),
                order.getPaymentInfo(),
                order.getLines().stream()
                        .map(line -> new OrderLineResponse(
                                line.getVariantId(),
                                line.getProductCode(),
                                line.getVariantCode(),
                                line.getTitle(),
                                line.getLabel(),
                                line.getQuantity(),
                                line.getUnitPrice(),
                                line.getLineTotal(),
                                line.getVatRate()))
                        .toList(),
                totals.getSubtotal(),
                totals.getShipping(),
                totals.getPaymentFee(),
                totals.getTotal(),
                totals.getVatTotal(),
                invoice(order.getInvoice()),
                order.getDiscountCode(),
                totals.getDiscount(),
                customerStatusName(order),
                order.getShippedAt(),
                order.getReadyAt(),
                order.getDeliveredAt(),
                order.getRefundedTotal(),
                order.getParcels().stream()
                        .map(parcel -> new OrderParcelResponse(
                                parcel.getCarrier(),
                                parcel.getTrackingNumber(),
                                parcel.getTrackingUrl(),
                                parcel.getShippedAt()))
                        .toList(),
                paymentAction,
                marketplace(order),
                cancellableUntil(order));
    }

    /**
     * Fino a quando il cliente puo' annullare l'ordine da solo; nullo se non puo' (piu'). Gli ordini dei
     * marketplace si annullano li'.
     */
    @Nullable
    Instant cancellableUntil(ShopOrder order) {
        if (order.getChannel() == OrderChannel.MARKETPLACE || !order.getStatus().isBeforeShipping()) {
            return null;
        }
        int minutes = settings.findFirstByOrderByCreatedAtAsc()
                .orElseGet(ShopSettings::new)
                .getCustomerCancelMinutes();
        Instant until = order.getPlacedAt().plus(Duration.ofMinutes(minutes));
        return until.isAfter(clock.instant()) ? until : null;
    }

    /** Stato dell'azienda, se il cliente lo puo' vedere. */
    @Nullable
    String customerStatusName(ShopOrder order) {
        return customStatus(order)
                .filter(CustomOrderStatus::isVisibleToCustomer)
                .map(CustomOrderStatus::getName)
                .orElse(null);
    }

    private Optional<CustomOrderStatus> customStatus(ShopOrder order) {
        return Optional.ofNullable(order.getCustomStatusId()).flatMap(statuses::findById);
    }

    OrderSummaryResponse toSummary(ShopOrder order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getNumber(),
                order.getStatus(),
                customStatus(order).map(CustomOrderStatus::getName).orElse(null),
                order.getPlacedAt(),
                (order.getCustomer().getFirstName() + " " + order.getCustomer().getLastName()).strip(),
                order.getCustomer().getEmail(),
                order.getTotal(),
                order.getCurrency(),
                paymentName(order),
                order.getDeliveryMethod(),
                order.isInvoiceRequested(),
                order.getPaidAt() != null,
                order.getChannel(),
                marketplace(order),
                order.isToComplete());
    }

    /** Sui marketplace incassa il canale: il suo nome vale come metodo di pagamento. */
    private String paymentName(ShopOrder order) {
        if (order.getMarketplace() != null) {
            return order.getMarketplace().getName();
        }
        PaymentMethod method = paymentMethods.get(order.getPaymentMethod());
        return method == null ? order.getPaymentMethod() : method.displayName();
    }

    private static @Nullable MarketplaceInfo marketplace(ShopOrder order) {
        MarketplaceOrigin origin = order.getMarketplace();
        return origin == null ? null : new MarketplaceInfo(origin.getCode(), origin.getName(), origin.getOrderId());
    }

    private static @Nullable AddressDto address(@Nullable OrderAddress address) {
        return address == null
                ? null
                : new AddressDto(
                        address.getLine(),
                        address.getPostalCode(),
                        address.getCity(),
                        address.getProvince(),
                        address.getCountry());
    }

    private static @Nullable InvoiceResponse invoice(@Nullable InvoiceDetails invoice) {
        return invoice == null
                ? null
                : new InvoiceResponse(
                        invoice.getName(),
                        invoice.getTaxCode(),
                        invoice.getVatId(),
                        invoice.getSdiCode(),
                        invoice.getPec(),
                        address(invoice.getAddress()));
    }
}
