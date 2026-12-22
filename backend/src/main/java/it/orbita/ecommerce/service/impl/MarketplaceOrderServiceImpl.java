package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.InvoiceRequest;
import it.orbita.ecommerce.dto.MarketplaceLineCompletion;
import it.orbita.ecommerce.dto.MarketplaceOption;
import it.orbita.ecommerce.dto.MarketplaceOrder;
import it.orbita.ecommerce.dto.MarketplaceOrderCompletion;
import it.orbita.ecommerce.dto.MarketplaceOrderImport;
import it.orbita.ecommerce.dto.OrderArticle;
import it.orbita.ecommerce.dto.OrderManagementResponse;
import it.orbita.ecommerce.entity.InvoiceDetails;
import it.orbita.ecommerce.entity.MarketplaceOrigin;
import it.orbita.ecommerce.entity.OrderAddress;
import it.orbita.ecommerce.entity.OrderCustomer;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.OrderGap;
import it.orbita.ecommerce.service.MarketplaceOrderService;
import it.orbita.ecommerce.service.OrderFulfillmentService;
import it.orbita.ecommerce.service.impl.MarketplacePricingServiceImpl.Extras;
import it.orbita.ecommerce.service.impl.MarketplacePricingServiceImpl.Item;
import it.orbita.ecommerce.service.impl.MarketplacePricingServiceImpl.Priced;
import it.orbita.ecommerce.service.impl.MarketplaceStockServiceImpl.StockUnavailable;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.shared.util.Strings;

/**
 * Ordini dei marketplace. Merce insufficiente e dati mancanti non fermano la registrazione: la vendita e'
 * gia' avvenuta, quindi l'ordine nasce comunque e segnala all'operatore cosa sistemare.
 */
@Service
@Transactional(readOnly = true)
class MarketplaceOrderServiceImpl implements MarketplaceOrderService {

    private static final String DEFAULT_CURRENCY = "EUR";
    private static final int MAX_NAME = 100;

    private final ShopOrderRepository orders;
    private final StorefrontRepository storefronts;
    private final OrderPlacementServiceImpl placement;
    private final MarketplacePricingServiceImpl pricing;
    private final MarketplaceStockServiceImpl stock;
    private final MarketplaceProgressServiceImpl progress;
    private final OrderFulfillmentService fulfillment;
    private final TenantTransactions transactions;
    private final Clock clock;

    MarketplaceOrderServiceImpl(
            ShopOrderRepository orders,
            StorefrontRepository storefronts,
            OrderPlacementServiceImpl placement,
            MarketplacePricingServiceImpl pricing,
            MarketplaceStockServiceImpl stock,
            MarketplaceProgressServiceImpl progress,
            OrderFulfillmentService fulfillment,
            TenantTransactions transactions,
            Clock clock) {
        this.orders = orders;
        this.storefronts = storefronts;
        this.placement = placement;
        this.pricing = pricing;
        this.stock = stock;
        this.progress = progress;
        this.fulfillment = fulfillment;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void receive(UUID tenantId, MarketplaceOrderImport sale) {
        withStockFallback(
                tenantId,
                unload -> orders.lockByMarketplace(sale.code(), sale.order().orderId())
                        .ifPresentOrElse(order -> update(order, sale, unload), () -> create(sale, unload)));
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OrderManagementResponse complete(UUID orderId, MarketplaceOrderCompletion request) {
        withStockFallback(TenantContext.require(), unload -> complete(lock(orderId), request, unload));
        return fulfillment.get(orderId);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OrderManagementResponse resolveStock(UUID orderId, boolean unload) {
        try {
            transactions.inTenant(TenantContext.require(), () -> {
                ShopOrder order = lock(orderId);
                if (!order.getGaps().contains(OrderGap.STOCK)) {
                    throw new InvalidStateException(
                            EcommerceErrorCode.ORDER_STATE,
                            "La merce dell'ordine " + order.getNumber() + " e' gia' a posto");
                }
                if (unload) {
                    stock.unload(order);
                } else {
                    order.stockMissing(false);
                }
                order.addNote(
                        unload ? "Merce scaricata dal magazzino" : "Merce sistemata a mano in magazzino",
                        clock.instant());
                return null;
            });
        } catch (StockUnavailable e) {
            throw new BusinessRuleException(EcommerceErrorCode.INSUFFICIENT_STOCK, String.valueOf(e.getMessage()));
        }
        return fulfillment.get(orderId);
    }

    @Override
    public List<OrderArticle> articles(String text) {
        return pricing.articles(text);
    }

    @Override
    public List<MarketplaceOption> marketplaces() {
        return orders.marketplaces().stream()
                .map(row -> new MarketplaceOption(
                        (String) row[0], (String) row[1], orders.countToComplete((String) row[0])))
                .toList();
    }

    @Override
    public long countToComplete(String marketplace) {
        return orders.countToComplete(marketplace);
    }

    /** Prova con lo scarico della merce; se non basta rifa' tutto senza, e l'ordine lo segnala. */
    private void withStockFallback(UUID tenantId, Consumer<Boolean> action) {
        try {
            run(tenantId, action, true);
        } catch (StockUnavailable e) {
            run(tenantId, action, false);
        }
    }

    private void run(UUID tenantId, Consumer<Boolean> action, boolean unload) {
        transactions.inTenant(tenantId, () -> {
            action.accept(unload);
            return null;
        });
    }

    private ShopOrder lock(UUID orderId) {
        return orders.lockById(orderId)
                .filter(order -> order.getMarketplace() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Ordine di un marketplace", orderId));
    }

    // --- dal canale ----------------------------------------------------------------------------

    private void create(MarketplaceOrderImport sale, boolean unload) {
        MarketplaceOrder data = sale.order();
        if (data.cancelled()) {
            return;
        }
        Storefront storefront = storefronts
                .findById(sale.storefrontId())
                .orElseThrow(() -> new ResourceNotFoundException("Insegna", sale.storefrontId()));
        OrderAddress address = address(data.address());
        InvoiceDetails invoice = invoice(data, address);
        String currency = Objects.requireNonNullElse(data.currency(), DEFAULT_CURRENCY);
        Priced priced = price(sale, currency, address, invoice);
        Instant now = clock.instant();
        ShopOrder order = new ShopOrder(
                placement.header(storefront.getId(), currency, storefront.getDefaultLanguage(), data.orderedAt()),
                customer(data.buyer()),
                data.note() == null ? null : MarketplacePricingServiceImpl.cut(data.note(), 1000),
                new ShopOrder.OrderDelivery(DeliveryMethod.SHIPPING, address, null, null, null, 1),
                sale.code(),
                priced.totals(),
                invoice,
                priced.lines());
        order.splitVat(priced.vat());
        MarketplaceOrigin origin = new MarketplaceOrigin(sale.code(), sale.name(), data.orderId(), data.ownStock());
        follow(origin, data);
        order.comeFrom(origin, priced.gaps(), now);
        noteTaxIds(order, data.buyer(), now);
        // Subito sul database: gli eventi che seguono portano l'azienda, che si conosce solo da qui.
        orders.saveAndFlush(order);
        unload(order, unload);
        placement.announce(order, false, null);
        progress.advance(order);
    }

    private void update(ShopOrder order, MarketplaceOrderImport sale, boolean unload) {
        MarketplaceOrder data = sale.order();
        follow(Objects.requireNonNull(order.getMarketplace()), data);
        if (data.cancelled()) {
            progress.cancel(order);
            return;
        }
        fillCustomer(order, data);
        if (order.isAwaitingCollection() && order.getGaps().contains(OrderGap.PRICES)) {
            Map<UUID, Integer> before = MarketplaceStockServiceImpl.quantities(order);
            String currency = Objects.requireNonNullElse(data.currency(), order.getCurrency());
            reprice(order, currency, price(sale, currency, order.getShippingAddress(), order.getInvoice()));
            moveStock(order, before, unload);
        }
        progress.advance(order);
    }

    private static void follow(MarketplaceOrigin origin, MarketplaceOrder data) {
        origin.paid(data.paidAt());
        origin.refunded(data.refunded());
        MarketplaceOrder.Parcel parcel = data.parcel();
        if (parcel != null) {
            origin.shipped(parcel.shippedAt(), cut(parcel.carrier()), cut(parcel.trackingNumber()));
        }
    }

    /** Aggiunge solo quello che manca: quello che c'e' puo' averlo corretto l'operatore. */
    private static void fillCustomer(ShopOrder order, MarketplaceOrder data) {
        OrderCustomer known = order.getCustomer();
        OrderCustomer read = customer(data.buyer());
        boolean anonymous = order.getGaps().contains(OrderGap.CUSTOMER);
        OrderAddress address = order.getGaps().contains(OrderGap.ADDRESS) ? address(data.address()) : null;
        OrderAddress current = order.getShippingAddress();
        boolean usable = address != null
                && (current == null
                        || address.isComplete() && current.getCountry().equals(address.getCountry()));
        order.completeCustomer(
                new OrderCustomer(
                        known.getEmail().isBlank() ? read.getEmail() : known.getEmail(),
                        anonymous ? read.getFirstName() : known.getFirstName(),
                        anonymous ? read.getLastName() : known.getLastName(),
                        known.getPhone() == null ? read.getPhone() : known.getPhone()),
                usable ? address : null);
    }

    private Priced price(
            MarketplaceOrderImport sale,
            String currency,
            @Nullable OrderAddress address,
            @Nullable InvoiceDetails invoice) {
        MarketplaceOrder data = sale.order();
        List<Item> items = data.lines().stream()
                .map(line -> new Item(
                        sale.variants().get(line.sku()),
                        line.sku(),
                        line.title().isBlank() ? line.sku() : line.title(),
                        line.quantity(),
                        line.unitPrice(),
                        null))
                .toList();
        boolean priced = items.stream().allMatch(item -> item.unitPrice() != null);
        Extras extras = priced
                ? Extras.reconcile(MarketplacePricingServiceImpl.articles(items), data.shipping(), data.total())
                : Extras.NONE;
        return pricing.price(
                items,
                extras,
                currency,
                address == null ? null : address.getCountry(),
                invoice == null ? null : invoice.getVatId());
    }

    private static OrderCustomer customer(MarketplaceOrder.Buyer buyer) {
        String name = Objects.requireNonNullElse(Strings.trimToNull(buyer.name()), "");
        int space = name.lastIndexOf(' ');
        return new OrderCustomer(
                MarketplacePricingServiceImpl.cut(Objects.requireNonNullElse(buyer.email(), ""), 200),
                space < 0
                        ? ""
                        : MarketplacePricingServiceImpl.cut(
                                name.substring(0, space).strip(), MAX_NAME),
                MarketplacePricingServiceImpl.cut(name.substring(space + 1), MAX_NAME),
                buyer.phone() == null ? null : MarketplacePricingServiceImpl.cut(buyer.phone(), 50));
    }

    private static @Nullable OrderAddress address(@Nullable AddressDto address) {
        return address == null ? null : OrderPlacementServiceImpl.toAddress(address);
    }

    /** Fattura da sola solo a chi ha dato una partita IVA valida; negli altri casi decide l'operatore. */
    private static @Nullable InvoiceDetails invoice(MarketplaceOrder data, @Nullable OrderAddress address) {
        MarketplaceOrder.Buyer buyer = data.buyer();
        String name = Strings.trimToNull(buyer.companyName() == null ? buyer.name() : buyer.companyName());
        if (buyer.vatId() == null || name == null || address == null || !address.isComplete()) {
            return null;
        }
        try {
            return OrderPlacementServiceImpl.invoice(
                    new InvoiceRequest(name, buyer.taxCode(), buyer.vatId(), null, null, null), data.address());
        } catch (BusinessRuleException invalid) {
            return null;
        }
    }

    private static void noteTaxIds(ShopOrder order, MarketplaceOrder.Buyer buyer, Instant now) {
        List<String> ids = new ArrayList<>();
        if (buyer.vatId() != null) {
            ids.add("partita IVA " + buyer.vatId());
        }
        if (buyer.taxCode() != null) {
            ids.add("codice fiscale " + buyer.taxCode());
        }
        if (!ids.isEmpty()) {
            order.addNote("Dati fiscali indicati dal cliente: " + String.join(", ", ids), now);
        }
    }

    // --- dall'operatore ------------------------------------------------------------------------

    private void complete(ShopOrder order, MarketplaceOrderCompletion request, boolean unload) {
        OrderCustomer known = order.getCustomer();
        order.completeCustomer(
                new OrderCustomer(
                        orElse(request.email(), known.getEmail()),
                        orElse(request.firstName(), known.getFirstName()),
                        orElse(request.lastName(), known.getLastName()),
                        request.phone() == null ? known.getPhone() : Strings.trimToNull(request.phone())),
                address(request.address()));
        if (request.invoice() != null) {
            requestInvoice(order, request);
        }
        Map<UUID, Integer> before = MarketplaceStockServiceImpl.quantities(order);
        if (!request.lines().isEmpty()) {
            reprice(order, order.getCurrency(), price(order, request.lines(), request.shipping()));
            moveStock(order, before, unload);
        } else if (order.isAwaitingCollection()) {
            // Paese o partita IVA possono cambiare le aliquote: si ricalcola con gli stessi importi.
            reprice(order, order.getCurrency(), priceAgain(order));
        }
        order.addNote("Dati completati dall'operatore", clock.instant());
        progress.advance(order);
    }

    private static void requestInvoice(ShopOrder order, MarketplaceOrderCompletion request) {
        if (order.getPaidAt() != null) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE,
                    "L'ordine " + order.getNumber() + " e' gia' stato incassato: emetti la fattura dalla fatturazione");
        }
        OrderAddress shipping = order.getShippingAddress();
        AddressDto fallback = shipping == null || !shipping.isComplete()
                ? null
                : new AddressDto(
                        shipping.getLine(),
                        shipping.getPostalCode(),
                        shipping.getCity(),
                        shipping.getProvince(),
                        shipping.getCountry());
        order.requestInvoice(Objects.requireNonNull(OrderPlacementServiceImpl.invoice(request.invoice(), fallback)));
    }

    private Priced price(ShopOrder order, List<MarketplaceLineCompletion> written, @Nullable BigDecimal shipping) {
        List<OrderLine> lines = order.getLines();
        if (written.size() != lines.size()) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.ORDER_STATE, "Le righe dell'ordine sono cambiate: riaprilo e riprova");
        }
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            MarketplaceLineCompletion line = written.get(i);
            items.add(new Item(
                    line.variantId(),
                    lines.get(i).getVariantCode(),
                    line.title().strip(),
                    lines.get(i).getQuantity(),
                    line.unitPrice(),
                    line.vatRate()));
        }
        OrderTotals known = order.getTotals();
        Extras extras = new Extras(
                shipping == null ? known.getShipping() : shipping.setScale(2),
                known.getDiscount().min(MarketplacePricingServiceImpl.articles(items)),
                known.getPaymentFee());
        return price(order, items, extras);
    }

    private Priced priceAgain(ShopOrder order) {
        boolean unpriced = order.getGaps().contains(OrderGap.PRICES);
        boolean unknown = order.getGaps().contains(OrderGap.PRODUCT);
        List<Item> items = order.getLines().stream()
                .map(line -> new Item(
                        line.getVariantId(),
                        line.getVariantCode(),
                        line.getTitle(),
                        line.getQuantity(),
                        unpriced ? null : line.getUnitPrice(),
                        unknown ? null : line.getVatRate()))
                .toList();
        OrderTotals known = order.getTotals();
        return price(order, items, new Extras(known.getShipping(), known.getDiscount(), known.getPaymentFee()));
    }

    private Priced price(ShopOrder order, List<Item> items, Extras extras) {
        OrderAddress address = order.getShippingAddress();
        InvoiceDetails invoice = order.getInvoice();
        return pricing.price(
                items,
                extras,
                order.getCurrency(),
                address == null ? null : address.getCountry(),
                invoice == null ? null : invoice.getVatId());
    }

    private static void reprice(ShopOrder order, String currency, Priced priced) {
        order.reprice(currency, priced.lines(), priced.totals(), priced.vat(), priced.gaps());
    }

    // --- magazzino -----------------------------------------------------------------------------

    private void unload(ShopOrder order, boolean unload) {
        if (unload) {
            stock.unload(order);
        } else {
            order.stockMissing(true);
        }
    }

    /** Se sono cambiati gli articoli, rientra quello che era uscito ed esce quello giusto. */
    private void moveStock(ShopOrder order, Map<UUID, Integer> before, boolean unload) {
        if (!before.equals(MarketplaceStockServiceImpl.quantities(order))) {
            stock.giveBack(order, before);
            unload(order, unload);
        }
    }

    private static String orElse(@Nullable String written, String known) {
        return written == null ? known : written.strip();
    }

    private static @Nullable String cut(@Nullable String text) {
        String trimmed = Strings.trimToNull(text);
        return trimmed == null ? null : MarketplacePricingServiceImpl.cut(trimmed, MAX_NAME);
    }
}
