package it.orbita.ecommerce.service.impl;

import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.CartRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.CheckoutQuote;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.CheckoutResponse;
import it.orbita.ecommerce.dto.DiscountLine;
import it.orbita.ecommerce.dto.InvoiceRequest;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PaymentOption;
import it.orbita.ecommerce.dto.PickupOption;
import it.orbita.ecommerce.dto.PlaceOrderRequest;
import it.orbita.ecommerce.dto.ShopPrice;
import it.orbita.ecommerce.dto.VatLine;
import it.orbita.ecommerce.entity.Cart;
import it.orbita.ecommerce.entity.InvoiceDetails;
import it.orbita.ecommerce.entity.OrderAddress;
import it.orbita.ecommerce.entity.OrderCustomer;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.ShippingZone;
import it.orbita.ecommerce.entity.ShopAccount;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.payment.PaymentContext;
import it.orbita.ecommerce.payment.PaymentMethod;
import it.orbita.ecommerce.payment.PaymentStart;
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
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.TaxIds;

/**
 * Checkout dell'ospite: la merce resta prenotata per i minuti del magazzino (il timer del cliente),
 * poi l'ordine prosegue secondo il metodo di pagamento. I conti stanno in {@link CheckoutPricingServiceImpl}.
 */
@Service
@Transactional(readOnly = true)
class CheckoutServiceImpl implements CheckoutService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TOKEN_PLACEHOLDER = "{token}";

    private final CartRepository carts;
    private final ShopCartService cartViews;
    private final ShopSupportServiceImpl support;
    private final CheckoutPricingServiceImpl pricing;
    private final ReservationService reservations;
    private final ShopOrderRepository orders;
    private final ShopSettingsRepository settings;
    private final OrderViewServiceImpl views;
    private final ShopAccountTokenServiceImpl accounts;
    private final ShopMessageServiceImpl messages;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @SuppressWarnings("java:S107") // il checkout coordina carrello, magazzino, ordini ed estensioni
    CheckoutServiceImpl(
            CartRepository carts,
            ShopCartService cartViews,
            ShopSupportServiceImpl support,
            CheckoutPricingServiceImpl pricing,
            ReservationService reservations,
            ShopOrderRepository orders,
            ShopSettingsRepository settings,
            OrderViewServiceImpl views,
            ShopAccountTokenServiceImpl accounts,
            ShopMessageServiceImpl messages,
            ApplicationEventPublisher events,
            Clock clock) {
        this.carts = carts;
        this.cartViews = cartViews;
        this.support = support;
        this.pricing = pricing;
        this.reservations = reservations;
        this.orders = orders;
        this.settings = settings;
        this.views = views;
        this.accounts = accounts;
        this.messages = messages;
        this.events = events;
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
        List<String> countries = new ArrayList<>(new TreeSet<>(
                zones.stream().flatMap(zone -> zone.getCountries().stream()).toList()));
        List<PickupOption> pickups = needsDelivery
                ? pricing.activePickupPoints().stream()
                        .map(point -> new PickupOption(
                                point.getId(),
                                point.getName(),
                                point.getAddress(),
                                point.getOpeningHours(),
                                support.price(point.getFee(), cart.getCurrency())))
                        .toList()
                : List.of();
        return new CheckoutResponse(
                reservation.expiresAt(),
                reservation.shipments(),
                reservation.chargeSplitShipments(),
                needsDelivery,
                countries,
                zones.stream().anyMatch(ShippingZone::isAllOtherCountries),
                pickups,
                paymentOptions(cart, needsDelivery),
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
        DeliveryMethod method = deliveryMethod(items, request);
        AddressDto shippingAddress = request.shippingAddress();
        String returnUrl = returnUrl(request.returnUrl(), domain);
        InvoiceDetails invoice = invoice(request.invoice(), shippingAddress);
        Pricing result = pricing.price(
                cart,
                items,
                reservation,
                new Choice(
                        method,
                        country(method, shippingAddress, invoice),
                        request.shippingRateId(),
                        request.pickupPointId(),
                        request.paymentMethod(),
                        request.discountCode(),
                        request.email(),
                        invoice == null ? null : invoice.getVatId()),
                true);
        Delivery delivery = result.delivery();
        if (delivery.pickupPoint() != null) {
            // La merce si preleva prima dal magazzino del punto di ritiro.
            reservation = reservations.reallocate(
                    reservation.id(), delivery.pickupPoint().getWarehouseId());
        }
        Instant now = clock.instant();
        ShopOrder order = orders.save(new ShopOrder(
                new ShopOrder.OrderHeader(
                        nextNumber(), randomToken(), storefront.getId(), cart.getCurrency(), cart.getLanguage(), now),
                new OrderCustomer(
                        request.email().trim().toLowerCase(Locale.ROOT),
                        request.firstName().trim(),
                        request.lastName().trim(),
                        trimToNull(request.phone())),
                trimToNull(request.note()),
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
        accounts.account(accountSession).map(ShopAccount::getId).ifPresent(order::assignTo);
        Map<String, String> action =
                startPayment(order, result.payment(), reservation.id(), storefront, returnUrl, now);
        cart.empty(now);
        announce(order, action.isEmpty());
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

    /** Un ordine da pagare online si conferma al cliente solo quando il pagamento riesce. */
    private void announce(ShopOrder order, boolean confirmToCustomer) {
        events.publishEvent(new OrderPlaced(
                TenantContext.require(),
                order.getId(),
                order.getNumber(),
                order.getStatus(),
                order.getPaymentMethod()));
        if (!confirmToCustomer) {
            return;
        }
        Map<String, String> info = order.getPaymentInfo();
        String iban = info.getOrDefault("iban", "");
        messages.order(
                order,
                "order.placed",
                iban.isEmpty()
                        ? ""
                        : ShopMessageServiceImpl.text(
                                order,
                                "order.placed.transfer",
                                ShopMessageServiceImpl.amount(order, order.getTotal()),
                                iban,
                                info.getOrDefault("reference", order.getNumber())));
    }

    // --- passi del checkout --------------------------------------------------------------------

    private List<PaymentOption> paymentOptions(Cart cart, boolean needsDelivery) {
        List<DeliveryMethod> deliveries =
                needsDelivery ? List.of(DeliveryMethod.SHIPPING, DeliveryMethod.PICKUP) : List.of(DeliveryMethod.NONE);
        List<PaymentOption> options = new ArrayList<>();
        pricing.activePayments().forEach((method, config) -> {
            List<DeliveryMethod> supported =
                    deliveries.stream().filter(method::supports).toList();
            if (!supported.isEmpty()) {
                options.add(new PaymentOption(
                        method.code(),
                        method.displayName(),
                        method.description(),
                        support.price(method.fee(config), cart.getCurrency()),
                        supported));
            }
        });
        return options;
    }

    private static DeliveryMethod deliveryMethod(List<Item> items, PlaceOrderRequest request) {
        if (!CheckoutPricingServiceImpl.needsDelivery(items)) {
            return DeliveryMethod.NONE;
        }
        if (request.deliveryMethod() == DeliveryMethod.NONE) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.SHIPPING_NOT_AVAILABLE, "Scegli la spedizione o il ritiro in sede");
        }
        if (request.deliveryMethod() == DeliveryMethod.SHIPPING && request.shippingAddress() == null) {
            throw new BusinessRuleException(EcommerceErrorCode.INVALID_ADDRESS, "Manca l'indirizzo di spedizione");
        }
        return request.deliveryMethod();
    }

    /** Paese di destinazione: i prodotti virtuali seguono l'indirizzo di fatturazione, se c'e'. */
    private static @Nullable String country(
            DeliveryMethod method, @Nullable AddressDto shipping, @Nullable InvoiceDetails invoice) {
        if (method == DeliveryMethod.NONE && invoice != null) {
            return invoice.getAddress().getCountry();
        }
        return shipping == null ? null : shipping.country();
    }

    private static ShopOrder.OrderDelivery toDelivery(Delivery delivery, @Nullable AddressDto shippingAddress) {
        boolean shipping = delivery.method() == DeliveryMethod.SHIPPING;
        return new ShopOrder.OrderDelivery(
                delivery.method(),
                shipping && shippingAddress != null ? toAddress(shippingAddress) : null,
                delivery.rate() == null ? null : delivery.rate().getName(),
                delivery.pickupPoint() == null ? null : delivery.pickupPoint().getId(),
                delivery.pickupPoint() == null ? null : delivery.pickupPoint().getName(),
                shipping ? delivery.shipments() : 0);
    }

    /**
     * Fa proseguire l'ordine: pagamento differito (merce tenuta fino alla scadenza), alla consegna
     * (merce scaricata) oppure online (merce tenuta mentre il cliente paga). Restituisce i dati per
     * pagare nel browser, vuoti se il pagamento non e' online.
     */
    private Map<String, String> startPayment(
            ShopOrder order,
            PaymentMethod method,
            UUID reservationId,
            Storefront storefront,
            @Nullable String returnUrl,
            Instant now) {
        Map<String, String> config = pricing.configuration(method);
        String company = storefront.getCompanyName() != null ? storefront.getCompanyName() : storefront.getName();
        PaymentStart payment = method.start(
                new PaymentContext(
                        order.getNumber(),
                        order.getTotal(),
                        order.getCurrency(),
                        company,
                        order.getToken(),
                        returnUrl == null ? null : returnUrl.replace(TOKEN_PLACEHOLDER, order.getToken()),
                        order.getCustomer().getEmail()),
                config);
        if (payment.flow() == PaymentStart.PaymentFlow.ON_DELIVERY) {
            reservations.confirm(reservationId, order.getNumber());
            order.awaitPayment(reservationId, null, Map.of());
            order.confirmWithoutPayment(payment.instructions());
            return Map.of();
        }
        Instant dueAt = payment.holdFor() == null ? null : now.plus(payment.holdFor());
        if (dueAt != null) {
            reservations.extend(reservationId, dueAt);
        }
        order.awaitPayment(reservationId, dueAt, payment.instructions());
        if (payment.reference() != null) {
            order.linkPaymentReference(payment.reference());
        }
        return payment.action();
    }

    /**
     * La pagina dove torna il cliente dopo aver pagato: deve stare sul dominio del negozio (o su
     * localhost, in sviluppo) e contenere {@code {token}}, che diventa il segreto dell'ordine.
     */
    static @Nullable String returnUrl(@Nullable String url, String domain) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String trimmed = url.trim();
        try {
            URI uri = new URI(trimmed.replace(TOKEN_PLACEHOLDER, "token"));
            String scheme = uri.getScheme();
            String host = uri.getHost();
            boolean web = "https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme);
            boolean ownHost = host != null
                    && (host.equalsIgnoreCase(domain) || host.equals("localhost") || host.equals("127.0.0.1"));
            if (web && ownHost && trimmed.contains(TOKEN_PLACEHOLDER)) {
                return trimmed;
            }
        } catch (URISyntaxException e) {
            // segue l'errore sotto
        }
        throw new BusinessRuleException(
                EcommerceErrorCode.INVALID_RETURN_URL, "L'indirizzo di ritorno del pagamento non e' valido");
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

    // --- dati dell'ordine ----------------------------------------------------------------------

    private static @Nullable InvoiceDetails invoice(@Nullable InvoiceRequest request, @Nullable AddressDto shipping) {
        if (request == null) {
            return null;
        }
        String taxCode = trimToNull(request.taxCode());
        String vatId = trimToNull(request.vatId());
        taxCode = taxCode == null ? null : TaxIds.normalize(taxCode);
        vatId = vatId == null ? null : TaxIds.normalize(vatId);
        if (taxCode == null && vatId == null) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "Per la fattura serve il codice fiscale o la partita IVA");
        }
        AddressDto address = request.address() != null ? request.address() : shipping;
        if (address == null) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "Per la fattura serve l'indirizzo di fatturazione");
        }
        if (address.country().equals("IT")) {
            requireItalianCodes(taxCode, vatId);
        }
        return new InvoiceDetails(
                request.name().trim(),
                taxCode,
                vatId,
                upper(request.sdiCode()),
                trimToNull(request.pec()),
                toAddress(address));
    }

    /** Meglio fermarsi qui che farsi scartare la fattura: il cliente puo' ancora correggere. */
    private static void requireItalianCodes(@Nullable String taxCode, @Nullable String vatId) {
        if (vatId != null && !TaxIds.isVatId(vatId)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "La partita IVA non e' valida: controllala");
        }
        if (taxCode != null && !TaxIds.isTaxCode(taxCode)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "Il codice fiscale non e' valido: controllalo");
        }
    }

    private static OrderAddress toAddress(AddressDto address) {
        return new OrderAddress(
                address.line().trim(),
                address.postalCode().trim(),
                address.city().trim(),
                trimToNull(address.province()),
                address.country());
    }

    private String nextNumber() {
        ShopSettings current = settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
        String number = current.nextOrderNumber();
        settings.save(current);
        return number;
    }

    private static String randomToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static @Nullable String upper(@Nullable String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private static @Nullable String trimToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
