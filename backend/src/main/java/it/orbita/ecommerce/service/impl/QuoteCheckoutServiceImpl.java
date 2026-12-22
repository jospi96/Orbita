package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.ecommerce.dao.QuoteRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.CheckoutQuote;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PlaceOrderRequest;
import it.orbita.ecommerce.dto.PublicQuoteLine;
import it.orbita.ecommerce.dto.PublicQuoteResponse;
import it.orbita.ecommerce.dto.QuoteAcceptRequest;
import it.orbita.ecommerce.dto.QuoteExtensionRequest;
import it.orbita.ecommerce.dto.QuoteOrderRequest;
import it.orbita.ecommerce.dto.ShopPrice;
import it.orbita.ecommerce.dto.VatLine;
import it.orbita.ecommerce.entity.InvoiceDetails;
import it.orbita.ecommerce.entity.OrderCustomer;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.OrderVat;
import it.orbita.ecommerce.entity.PickupPoint;
import it.orbita.ecommerce.entity.Quote;
import it.orbita.ecommerce.entity.QuoteLine;
import it.orbita.ecommerce.entity.ShippingZone;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.QuoteStatus;
import it.orbita.ecommerce.payment.PaymentMethod;
import it.orbita.ecommerce.service.QuoteCheckoutService;
import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.inventory.service.ReservationService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

/**
 * Acquisto di un preventivo dal suo link. I prezzi e la spedizione sono quelli scritti dall'operatore;
 * l'IVA segue il paese del cliente come nel checkout. La merce del magazzino si prenota alla conferma.
 */
@Service
@Transactional(readOnly = true)
class QuoteCheckoutServiceImpl implements QuoteCheckoutService {

    private final QuoteRepository quotes;
    private final ShopOrderRepository orders;
    private final ShopSupportServiceImpl support;
    private final CheckoutPricingServiceImpl pricing;
    private final OrderVatServiceImpl vatRules;
    private final OrderPlacementServiceImpl placement;
    private final ReservationService reservations;
    private final OrderViewServiceImpl views;
    private final CustomerAccountService accounts;
    private final ShopMessageServiceImpl messages;
    private final Clock clock;

    @SuppressWarnings("java:S107") // come il checkout: preventivo, magazzino, ordini e pagamento
    QuoteCheckoutServiceImpl(
            QuoteRepository quotes,
            ShopOrderRepository orders,
            ShopSupportServiceImpl support,
            CheckoutPricingServiceImpl pricing,
            OrderVatServiceImpl vatRules,
            OrderPlacementServiceImpl placement,
            ReservationService reservations,
            OrderViewServiceImpl views,
            CustomerAccountService accounts,
            ShopMessageServiceImpl messages,
            Clock clock) {
        this.quotes = quotes;
        this.orders = orders;
        this.support = support;
        this.pricing = pricing;
        this.vatRules = vatRules;
        this.placement = placement;
        this.reservations = reservations;
        this.views = views;
        this.accounts = accounts;
        this.messages = messages;
        this.clock = clock;
    }

    /** Conti del preventivo per le scelte del cliente, nella valuta del preventivo. */
    private record Totals(
            DeliveryMethod method,
            @Nullable PickupPoint pickupPoint,
            @Nullable PaymentMethod payment,
            BigDecimal shipping,
            BigDecimal paymentFee,
            BigDecimal total,
            List<OrderVat> vat,
            OrderVatServiceImpl.VatPolicy policy) {

        BigDecimal vatTotal() {
            return vat.stream().map(OrderVat::getVat).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    @Override
    public PublicQuoteResponse get(String domain, String token) {
        return toResponse(visible(quotes.findByToken(token), domain));
    }

    @Override
    @Transactional
    public PublicQuoteResponse accept(String domain, String token, QuoteAcceptRequest request) {
        Quote quote = visible(quotes.lockByToken(token), domain);
        requireRevision(quote, request.revision());
        boolean first = quote.getAcceptedAt() == null;
        quote.accept(today(), clock.instant());
        if (first) {
            messages.quoteNotice(quote, "quote.accepted", null);
        }
        return toResponse(quote);
    }

    @Override
    @Transactional
    public PublicQuoteResponse askExtension(String domain, String token, QuoteExtensionRequest request) {
        Quote quote = visible(quotes.lockByToken(token), domain);
        boolean first = quote.getExtensionAskedAt() == null;
        String note = Strings.trimToNull(request.note());
        quote.askExtension(note, clock.instant());
        if (first) {
            messages.quoteNotice(quote, "quote.extension", note);
        }
        return toResponse(quote);
    }

    @Override
    public CheckoutQuote summary(String domain, String token, CheckoutQuoteRequest request) {
        Quote quote = visible(quotes.findByToken(token), domain);
        Totals totals = totals(
                quote,
                request.deliveryMethod(),
                request.country(),
                request.pickupPointId(),
                request.paymentMethod(),
                request.vatId(),
                false);
        String currency = quote.getCurrency();
        ShopPrice zero = new ShopPrice(BigDecimal.ZERO.setScale(2), currency);
        return new CheckoutQuote(
                List.of(),
                null,
                totals.method() == DeliveryMethod.SHIPPING ? 1 : 0,
                zero,
                new ShopPrice(quote.getSubtotal(), currency),
                List.of(),
                zero,
                null,
                null,
                new ShopPrice(totals.shipping(), currency),
                new ShopPrice(totals.paymentFee(), currency),
                new ShopPrice(totals.total(), currency),
                new ShopPrice(totals.vatTotal(), currency),
                totals.vat().stream()
                        .filter(share -> share.getVat().signum() > 0)
                        .map(share -> new VatLine(share.getRate(), share.getVat()))
                        .toList());
    }

    @Override
    @Transactional
    public OrderResponse order(
            String domain, String token, QuoteOrderRequest request, @Nullable String accountSession) {
        Storefront storefront = support.storefront(domain);
        // Preventivo bloccato: due conferme insieme non devono fare due ordini.
        Quote quote = visible(quotes.lockByToken(token), domain);
        requireRevision(quote, request.revision());
        quote.requirePurchasable(today());
        PlaceOrderRequest choice = request.order();
        DeliveryMethod method = OrderPlacementServiceImpl.deliveryMethod(quote.needsDelivery(), choice);
        AddressDto address = choice.shippingAddress();
        OrderPlacementServiceImpl.requireValidAddresses(method, choice);
        String returnUrl = OrderPlacementServiceImpl.returnUrl(choice.returnUrl(), domain);
        InvoiceDetails invoice = OrderPlacementServiceImpl.invoice(choice.invoice(), address);
        Totals totals = totals(
                quote,
                method,
                OrderPlacementServiceImpl.country(method, address, invoice),
                choice.pickupPointId(),
                choice.paymentMethod(),
                invoice == null ? null : invoice.getVatId(),
                true);
        Instant now = clock.instant();
        ShopOrder.OrderHeader header =
                placement.header(storefront.getId(), quote.getCurrency(), quote.getLanguage(), now);
        ReservationResponse reservation = reserve(quote, totals.pickupPoint());
        boolean shipped = method == DeliveryMethod.SHIPPING;
        ShopOrder order = orders.save(new ShopOrder(
                header,
                OrderPlacementServiceImpl.customer(choice),
                Strings.trimToNull(choice.note()),
                new ShopOrder.OrderDelivery(
                        method,
                        shipped && address != null ? OrderPlacementServiceImpl.toAddress(address) : null,
                        null,
                        totals.pickupPoint() == null
                                ? null
                                : totals.pickupPoint().getId(),
                        totals.pickupPoint() == null
                                ? null
                                : totals.pickupPoint().getName(),
                        shipped ? Math.max(reservation == null ? 1 : reservation.shipments(), 1) : 0),
                totals.payment().code(),
                new OrderTotals(
                        quote.getSubtotal(),
                        BigDecimal.ZERO,
                        totals.shipping(),
                        totals.paymentFee(),
                        totals.total(),
                        totals.vatTotal(),
                        support.toEuros(totals.total(), quote.getCurrency())),
                invoice,
                quote.getLines().stream()
                        .map(line -> toOrderLine(line, totals.policy()))
                        .toList()));
        order.splitVat(totals.vat());
        order.comeFrom(quote.getId(), quote.getNumber(), now);
        accounts.find(accountSession).map(CustomerIdentity::id).ifPresent(order::assignTo);
        Map<String, String> action = placement.startPayment(
                order, totals.payment(), reservation == null ? null : reservation.id(), storefront, returnUrl, now);
        quote.ordered(order.getId(), order.getNumber());
        placement.announce(order, action.isEmpty(), null);
        return views.toResponse(order, action);
    }

    private static OrderLine toOrderLine(QuoteLine line, OrderVatServiceImpl.VatPolicy policy) {
        return new OrderLine(
                        line.getVariantId(),
                        line.getProductCode(),
                        line.getVariantCode(),
                        line.getTitle(),
                        line.getLabel(),
                        line.getQuantity(),
                        line.getUnitPrice(),
                        line.getLineTotal(),
                        policy.rateFor(line.getVatRate()))
                .asQuoted(line.isToOrder(), line.getUnitCost());
    }

    /** Prenota gli articoli del magazzino; nullo se il preventivo ha solo righe libere. */
    private @Nullable ReservationResponse reserve(Quote quote, @Nullable PickupPoint pickupPoint) {
        Map<UUID, Integer> quantities = new LinkedHashMap<>();
        quote.getLines().stream()
                .filter(line -> line.getVariantId() != null)
                .forEach(line -> quantities.merge(line.getVariantId(), line.getQuantity(), Integer::sum));
        if (quantities.isEmpty()) {
            return null;
        }
        ReservationResponse reservation = reservations.reserve(new ReservationRequest(
                "quote:" + quote.getId(),
                quantities.entrySet().stream()
                        .map(e -> new ReservationLineRequest(e.getKey(), e.getValue()))
                        .toList()));
        return pickupPoint == null
                ? reservation
                : reservations.reallocate(reservation.id(), pickupPoint.getWarehouseId());
    }

    // --- conti ---------------------------------------------------------------------------------

    /** In modo {@code strict} (conferma) una scelta mancante o non valida e' un errore. */
    private Totals totals(
            Quote quote,
            DeliveryMethod wanted,
            @Nullable String country,
            @Nullable UUID pickupPointId,
            @Nullable String paymentMethod,
            @Nullable String vatId,
            boolean strict) {
        String currency = quote.getCurrency();
        DeliveryMethod method = quote.needsDelivery() ? wanted : DeliveryMethod.NONE;
        PickupPoint pickup = null;
        BigDecimal shipping = BigDecimal.ZERO.setScale(2);
        if (method == DeliveryMethod.SHIPPING) {
            shipping = quote.getShipping();
            if (strict && !shipsTo(country)) {
                throw new BusinessRuleException(
                        EcommerceErrorCode.SHIPPING_NOT_AVAILABLE, "Non spediamo in questo paese");
            }
        } else if (method == DeliveryMethod.PICKUP) {
            pickup = pickupPoint(pickupPointId, strict);
            shipping = pickup == null ? shipping : pricing.convert(pickup.getFee(), currency);
        }
        Optional<Map.Entry<PaymentMethod, Map<String, String>>> payment = pricing.activePayments().entrySet().stream()
                .filter(e ->
                        e.getKey().code().equals(paymentMethod) && e.getKey().supports(method))
                .findFirst();
        if (payment.isEmpty() && strict) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.PAYMENT_NOT_AVAILABLE, "Il metodo di pagamento scelto non e' disponibile");
        }
        BigDecimal fee = payment.map(e -> pricing.convert(e.getKey().fee(e.getValue()), currency))
                .orElse(BigDecimal.ZERO.setScale(2));
        // Chi ritira compra in Italia, qualunque sia il suo paese.
        OrderVatServiceImpl.VatPolicy policy = vatRules.policy(method == DeliveryMethod.PICKUP ? null : country, vatId);
        BigDecimal accessories = shipping.add(fee);
        List<OrderVat> vat = OrderVatServiceImpl.split(
                quote.getLines().stream()
                        .map(line ->
                                new OrderVatServiceImpl.Part(policy.rateFor(line.getVatRate()), line.getLineTotal()))
                        .toList(),
                BigDecimal.ZERO,
                accessories,
                policy);
        return new Totals(
                method,
                pickup,
                payment.map(Map.Entry::getKey).orElse(null),
                shipping,
                fee,
                quote.getSubtotal().add(accessories),
                vat,
                policy);
    }

    private @Nullable PickupPoint pickupPoint(@Nullable UUID id, boolean strict) {
        PickupPoint point = pricing.activePickupPoints().stream()
                .filter(candidate -> candidate.getId().equals(id))
                .findFirst()
                .orElse(null);
        if (point == null && strict) {
            throw new BusinessRuleException(EcommerceErrorCode.PICKUP_NOT_AVAILABLE, "Scegli un punto di ritiro");
        }
        return point;
    }

    /** Il costo lo decide il preventivo, ma si spedisce solo nei paesi delle zone attive, se ce ne sono. */
    private boolean shipsTo(@Nullable String country) {
        List<ShippingZone> zones = pricing.activeZones();
        return country != null
                && (zones.isEmpty() || zones.stream().anyMatch(z -> z.isAllOtherCountries() || z.covers(country)));
    }

    // --- supporto ------------------------------------------------------------------------------

    /** Il cliente vede il preventivo solo dopo l'invio, e non le modifiche ancora da rimandare. */
    private Quote visible(Optional<Quote> found, String domain) {
        UUID storefrontId = support.storefront(domain).getId();
        Quote quote = found.filter(q -> q.getStorefrontId().equals(storefrontId) && q.getSentAt() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Preventivo", "***"));
        if (quote.getStatus() == QuoteStatus.DRAFT) {
            throw new InvalidStateException(
                    EcommerceErrorCode.QUOTE_STATE,
                    "Il preventivo " + quote.getNumber() + " e' in aggiornamento: te lo rimandiamo appena e' pronto");
        }
        if (quote.getStatus() == QuoteStatus.CANCELLED) {
            throw new InvalidStateException(
                    EcommerceErrorCode.QUOTE_STATE, "Il preventivo " + quote.getNumber() + " non e' piu' valido");
        }
        return quote;
    }

    private static void requireRevision(Quote quote, int revision) {
        if (quote.getRevision() != revision) {
            throw new InvalidStateException(
                    EcommerceErrorCode.QUOTE_CHANGED,
                    "Il preventivo e' stato aggiornato: ricontrollalo prima di confermare");
        }
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), QuoteServiceImpl.ZONE);
    }

    private PublicQuoteResponse toResponse(Quote quote) {
        boolean delivery = quote.needsDelivery();
        List<ShippingZone> zones = pricing.activeZones();
        OrderCustomer customer = quote.getCustomer();
        return new PublicQuoteResponse(
                quote.getNumber(),
                quote.getRevision(),
                quote.getStatus(),
                quote.isExpired(today()),
                quote.getExtensionAskedAt() != null,
                quote.getValidUntil(),
                quote.getPaymentMode(),
                quote.getCustomerMessage(),
                quote.getCurrency(),
                customer.getEmail(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getPhone(),
                quote.getLines().stream()
                        .map(line -> new PublicQuoteLine(
                                Strings.trimToNull(line.getVariantCode()),
                                line.getTitle(),
                                line.getLabel(),
                                line.getQuantity(),
                                line.getListPrice(),
                                line.getDiscountPercent(),
                                line.getUnitPrice(),
                                line.getLineTotal(),
                                line.getShipping()))
                        .toList(),
                quote.getSubtotal(),
                quote.getShipping(),
                quote.getSubtotal().add(quote.getShipping()),
                delivery,
                CheckoutPricingServiceImpl.countries(zones),
                zones.isEmpty() || zones.stream().anyMatch(ShippingZone::isAllOtherCountries),
                delivery ? pricing.pickupOptions(quote.getCurrency()) : List.of(),
                pricing.paymentOptions(quote.getCurrency(), delivery),
                quote.getOrderId() == null
                        ? null
                        : orders.findById(quote.getOrderId())
                                .map(ShopOrder::getToken)
                                .orElse(null));
    }
}
