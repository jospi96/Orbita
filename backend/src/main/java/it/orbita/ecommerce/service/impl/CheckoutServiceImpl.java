package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.ecommerce.dao.CartRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.CheckoutQuote;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.CheckoutResponse;
import it.orbita.ecommerce.dto.DiscountLine;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PlaceOrderRequest;
import it.orbita.ecommerce.dto.ShopPrice;
import it.orbita.ecommerce.dto.VatLine;
import it.orbita.ecommerce.entity.Cart;
import it.orbita.ecommerce.entity.InvoiceDetails;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.ShippingZone;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.service.CheckoutService;
import it.orbita.ecommerce.service.ShopCartService;
import it.orbita.ecommerce.service.impl.CheckoutPricingServiceImpl.Choice;
import it.orbita.ecommerce.service.impl.CheckoutPricingServiceImpl.Delivery;
import it.orbita.ecommerce.service.impl.CheckoutPricingServiceImpl.Item;
import it.orbita.ecommerce.service.impl.CheckoutPricingServiceImpl.Pricing;
import it.orbita.ecommerce.service.impl.DiscountEngineServiceImpl.Discounts;
import it.orbita.inventory.dto.ReservationAllocation;
import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.ReservationService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

/**
 * Checkout dell'ospite: la merce resta prenotata per i minuti del magazzino (il timer del cliente),
 * poi l'ordine prosegue secondo il metodo di pagamento. I conti stanno in {@link CheckoutPricingServiceImpl}.
 */
@Service
@Transactional(readOnly = true)
class CheckoutServiceImpl implements CheckoutService {

    private final CartRepository carts;
    private final ShopCartService cartViews;
    private final ShopSupportServiceImpl support;
    private final CheckoutPricingServiceImpl pricing;
    private final ReservationService reservations;
    private final ShopOrderRepository orders;
    private final OrderPlacementServiceImpl placement;
    private final OrderViewServiceImpl views;
    private final CustomerAccountService accounts;
    private final Clock clock;

    CheckoutServiceImpl(
            CartRepository carts,
            ShopCartService cartViews,
            ShopSupportServiceImpl support,
            CheckoutPricingServiceImpl pricing,
            ReservationService reservations,
            ShopOrderRepository orders,
            OrderPlacementServiceImpl placement,
            OrderViewServiceImpl views,
            CustomerAccountService accounts,
            Clock clock) {
        this.carts = carts;
        this.cartViews = cartViews;
        this.support = support;
        this.pricing = pricing;
        this.reservations = reservations;
        this.orders = orders;
        this.placement = placement;
        this.views = views;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CheckoutResponse start(String domain, String cartToken) {
        Storefront storefront = support.storefront(domain);
        Cart cart = cart(storefront, cartToken);
        if (cart.getLines().isEmpty()) {
            throw new BusinessRuleException(EcommerceErrorCode.CART_EMPTY, "Il carrello e' vuoto");
        }
        boolean needsDelivery = CheckoutPricingServiceImpl.needsDelivery(pricing.items(cart));
        ReservationResponse reservation = currentHold(cart).orElseGet(() -> {
            ReservationResponse created = reservations.reserve(new ReservationRequest(
                    "cart:" + cart.getId(),
                    cart.getLines().entrySet().stream()
                            .map(e -> new ReservationLineRequest(e.getKey(), e.getValue()))
                            .toList()));
            cart.holdWith(created.id());
            return created;
        });
        List<ShippingZone> zones = pricing.activeZones();
        return new CheckoutResponse(
                reservation.expiresAt(),
                reservation.shipments(),
                reservation.chargeSplitShipments(),
                needsDelivery,
                CheckoutPricingServiceImpl.countries(zones),
                zones.stream().anyMatch(ShippingZone::isAllOtherCountries),
                needsDelivery ? pricing.pickupOptions(cart.getCurrency()) : List.of(),
                pricing.paymentOptions(cart.getCurrency(), needsDelivery),
                cartViews.get(domain, cartToken));
    }

    @Override
    public CheckoutQuote quote(String domain, String cartToken, CheckoutQuoteRequest request) {
        Cart cart = cart(support.storefront(domain), cartToken);
        ReservationResponse reservation = requireHold(cart);
        Pricing result = pricing.price(
                cart,
                pricing.items(cart),
                reservation,
                new Choice(
                        request.deliveryMethod(),
                        request.country(),
                        request.shippingRateId(),
                        request.pickupPointId(),
                        request.paymentMethod(),
                        request.discountCode(),
                        null,
                        request.vatId()),
                false);
        String currency = cart.getCurrency();
        Delivery delivery = result.delivery();
        Discounts discounts = result.discounts();
        return new CheckoutQuote(
                delivery.options(),
                delivery.rate() == null ? null : delivery.rate().getId(),
                delivery.shipments(),
                new ShopPrice(result.extraShipments(), currency),
                new ShopPrice(result.subtotal(), currency),
                discounts.lines().stream()
                        .map(line -> new DiscountLine(
                                line.label(), new ShopPrice(line.amount().amount(), currency)))
                        .toList(),
                new ShopPrice(result.discount(), currency),
                discounts.code(),
                discounts.codeError(),
                new ShopPrice(result.shipping(), currency),
                new ShopPrice(result.paymentFee(), currency),
                new ShopPrice(result.total(), currency),
                new ShopPrice(result.vatTotal(), currency),
                result.vat().stream()
                        .filter(share -> share.getVat().signum() > 0)
                        .map(share -> new VatLine(share.getRate(), share.getVat()))
                        .toList());
    }

    @Override
    @Transactional
    public OrderResponse place(
            String domain, String cartToken, PlaceOrderRequest request, @Nullable String accountSession) {
        Storefront storefront = support.storefront(domain);
        Cart cart = cart(storefront, cartToken);
        ReservationResponse reservation = requireHold(cart);
        List<Item> items = pricing.items(cart);
        DeliveryMethod method =
                OrderPlacementServiceImpl.deliveryMethod(CheckoutPricingServiceImpl.needsDelivery(items), request);
        AddressDto shippingAddress = request.shippingAddress();
        OrderPlacementServiceImpl.requireValidAddresses(method, request);
        String returnUrl = OrderPlacementServiceImpl.returnUrl(request.returnUrl(), domain);
        InvoiceDetails invoice = OrderPlacementServiceImpl.invoice(request.invoice(), shippingAddress);
        Pricing result = pricing.price(
                cart,
                items,
                reservation,
                new Choice(
                        method,
                        OrderPlacementServiceImpl.country(method, shippingAddress, invoice),
                        request.shippingRateId(),
                        request.pickupPointId(),
                        request.paymentMethod(),
                        request.discountCode(),
                        request.email(),
                        invoice == null ? null : invoice.getVatId()),
                true);
        Instant now = clock.instant();
        ShopOrder.OrderHeader header =
                placement.header(storefront.getId(), cart.getCurrency(), cart.getLanguage(), now);
        Delivery delivery = result.delivery();
        if (delivery.pickupPoint() != null) {
            // La merce si preleva prima dal magazzino del punto di ritiro.
            reservation = reservations.reallocate(
                    reservation.id(), delivery.pickupPoint().getWarehouseId());
        }
        ShopOrder order = orders.save(new ShopOrder(
                header,
                OrderPlacementServiceImpl.customer(request),
                Strings.trimToNull(request.note()),
                toDelivery(delivery, shippingAddress),
                result.payment().code(),
                new OrderTotals(
                        result.subtotal(),
                        result.discount(),
                        result.shipping(),
                        result.paymentFee(),
                        result.total(),
                        result.vatTotal(),
                        result.totalEur()),
                invoice,
                items.stream().map(item -> item.toLine(result.vatPolicy())).toList()));
        order.splitVat(result.vat());
        order.useDiscountCode(result.discounts().code());
        accounts.find(accountSession).map(CustomerIdentity::id).ifPresent(order::assignTo);
        Map<String, String> action =
                placement.startPayment(order, result.payment(), reservation.id(), storefront, returnUrl, now);
        cart.empty(now);
        placement.announce(order, action.isEmpty(), cart.getId());
        return views.toResponse(order, action);
    }

    @Override
    public OrderResponse order(String domain, String orderToken) {
        Storefront storefront = support.storefront(domain);
        return orders.findByToken(orderToken)
                .filter(order -> order.getStorefrontId().equals(storefront.getId()))
                .map(views::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", "***"));
    }

    // --- passi del checkout --------------------------------------------------------------------

    private static ShopOrder.OrderDelivery toDelivery(Delivery delivery, @Nullable AddressDto shippingAddress) {
        boolean shipping = delivery.method() == DeliveryMethod.SHIPPING;
        return new ShopOrder.OrderDelivery(
                delivery.method(),
                shipping && shippingAddress != null ? OrderPlacementServiceImpl.toAddress(shippingAddress) : null,
                delivery.rate() == null ? null : delivery.rate().getName(),
                delivery.pickupPoint() == null ? null : delivery.pickupPoint().getId(),
                delivery.pickupPoint() == null ? null : delivery.pickupPoint().getName(),
                shipping ? delivery.shipments() : 0);
    }

    // --- prenotazione --------------------------------------------------------------------------

    private Cart cart(Storefront storefront, String token) {
        Cart cart = carts.findByToken(token)
                .filter(found -> found.getStorefrontId().equals(storefront.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Carrello", "***"));
        if (cart.isExpired(clock.instant())) {
            throw new BusinessRuleException(EcommerceErrorCode.CART_EXPIRED, "Il carrello e' scaduto");
        }
        return cart;
    }

    /** La prenotazione del checkout se blocca ancora la merce del carrello; altrimenti la si rilascia. */
    private Optional<ReservationResponse> currentHold(Cart cart) {
        UUID id = cart.getReservationId();
        if (id == null) {
            return Optional.empty();
        }
        ReservationResponse reservation = reservations.get(id);
        boolean active = reservation.status() == ReservationStatus.ACTIVE;
        if (active && reservation.expiresAt().isAfter(clock.instant()) && sameLines(reservation, cart)) {
            return Optional.of(reservation);
        }
        if (active) {
            reservations.release(id);
        }
        cart.holdWith(null);
        return Optional.empty();
    }

    private ReservationResponse requireHold(Cart cart) {
        UUID id = cart.getReservationId();
        if (id == null) {
            throw new BusinessRuleException(EcommerceErrorCode.CHECKOUT_NOT_STARTED, "Il checkout non e' aperto");
        }
        ReservationResponse reservation = reservations.get(id);
        if (reservation.status() != ReservationStatus.ACTIVE
                || !reservation.expiresAt().isAfter(clock.instant())) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.CHECKOUT_EXPIRED,
                    "Il tempo per completare l'ordine e' scaduto: riapri il checkout");
        }
        if (!sameLines(reservation, cart)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.CART_CHANGED, "Il carrello e' cambiato: riapri il checkout");
        }
        return reservation;
    }

    private static boolean sameLines(ReservationResponse reservation, Cart cart) {
        Map<UUID, Integer> reserved = new HashMap<>();
        for (ReservationAllocation allocation : reservation.allocations()) {
            reserved.merge(allocation.variantId(), allocation.quantity(), Integer::sum);
        }
        return reserved.equals(cart.getLines());
    }
}
