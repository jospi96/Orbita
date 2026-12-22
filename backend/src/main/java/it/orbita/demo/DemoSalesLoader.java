package it.orbita.demo;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.CartCreateRequest;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.OrderQuery;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.OrderSettingsDto;
import it.orbita.ecommerce.dto.PlaceOrderRequest;
import it.orbita.ecommerce.dto.QuoteLineRequest;
import it.orbita.ecommerce.dto.QuoteRequest;
import it.orbita.ecommerce.dto.QuoteResponse;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.QuotePaymentMode;
import it.orbita.ecommerce.service.CheckoutService;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.ecommerce.service.OrderSettingsService;
import it.orbita.ecommerce.service.QuoteService;
import it.orbita.ecommerce.service.ShopCartService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

/**
 * Con il profilo "demo" riempie statistiche e preventivi del negozio demo: ordini gia' pagati negli
 * ultimi due mesi e due preventivi, una volta sola. Gli ordini passano dal checkout vero e poi si
 * spostano indietro nel tempo; durante il caricamento non partono avvisi ai clienti inventati.
 */
@Component
@Profile("demo")
@Order(6)
class DemoSalesLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSalesLoader.class);
    private static final String DOMAIN = "localhost";
    private static final String EMAIL_DOMAIN = "@clienti-demo.example";
    private static final int ORDERS = 36;
    private static final int DAYS = 60;

    /** Articoli con abbastanza giacenza: cosi' restano fermi alcuni degli altri. */
    private static final List<String> BEST_SELLERS = List.of(
            "SHAMPOO-NUTRI-250",
            "BALSAMO-IDRA-200",
            "MASCHERA-RIC-500",
            "OLIO-ARGAN-100",
            "LACCA-FORTE-300",
            "CERA-OPACA-100",
            "PETTINE-CARBONIO",
            "PHON-PRO-2200");

    /** Cliente inventato con il suo indirizzo. */
    private record Buyer(String firstName, String lastName, AddressDto address) {

        String email() {
            return firstName.toLowerCase(Locale.ITALIAN) + EMAIL_DOMAIN;
        }
    }

    private static final List<Buyer> BUYERS = List.of(
            new Buyer("Giulia", "Conti", new AddressDto("Via Garibaldi 12", "10122", "Torino", "TO", "IT")),
            new Buyer("Marco", "Greco", new AddressDto("Via Etnea 200", "95131", "Catania", "CT", "IT")),
            new Buyer("Sara", "Fontana", new AddressDto("Via Emilia 45", "41121", "Modena", "MO", "IT")),
            new Buyer("Lena", "Schmidt", new AddressDto("Lindenstrasse 8", "10969", "Berlin", null, "DE")),
            new Buyer("Paolo", "Villa", new AddressDto("Via Torino 3", "20123", "Milano", "MI", "IT")),
            new Buyer("Claire", "Moreau", new AddressDto("Rue de Lyon 21", "75012", "Paris", null, "FR")));

    private final TenantService tenants;
    private final ShopCartService carts;
    private final CheckoutService checkout;
    private final OrderAdminService orders;
    private final OrderSettingsService orderSettings;
    private final QuoteService quotes;
    private final StorefrontAdminService storefronts;
    private final VariantLookupService variants;
    private final JdbcClient jdbc;
    private final Clock clock;

    DemoSalesLoader(
            TenantService tenants,
            ShopCartService carts,
            CheckoutService checkout,
            OrderAdminService orders,
            OrderSettingsService orderSettings,
            QuoteService quotes,
            StorefrontAdminService storefronts,
            VariantLookupService variants,
            JdbcClient jdbc,
            Clock clock) {
        this.tenants = tenants;
        this.carts = carts;
        this.checkout = checkout;
        this.orders = orders;
        this.orderSettings = orderSettings;
        this.quotes = quotes;
        this.storefronts = storefronts;
        this.variants = variants;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .ifPresent(shopId -> TenantContext.runAs(shopId, this::populate));
    }

    private void populate() {
        if (orders.search(OrderQuery.of(null, EMAIL_DOMAIN), 0, 1).total() > 0) {
            return;
        }
        OrderSettingsDto usual = orderSettings.get();
        orderSettings.update(withMessages(usual, false));
        try {
            placeOrders();
            createQuotes();
        } finally {
            orderSettings.update(withMessages(usual, usual.notifyEmail()));
        }
    }

    static OrderSettingsDto withMessages(OrderSettingsDto settings, boolean email) {
        return new OrderSettingsDto(
                settings.returnsEnabled(),
                settings.returnDays(),
                settings.refundShipping(),
                settings.returnInstructions(),
                settings.accountsEnabled(),
                settings.googleClientId(),
                email,
                email && settings.notifySms(),
                email && settings.notifyWhatsapp(),
                settings.customerCancelMinutes());
    }

    private void placeOrders() {
        List<UUID> articles = BEST_SELLERS.stream()
                .flatMap(code -> variants.search(code, 0, 1).items().stream())
                .map(VariantSummary::id)
                .toList();
        // Seme fisso: i dati sono gli stessi a ogni nuovo ambiente.
        Random random = new Random(7);
        int placed = 0;
        for (int i = 0; i < ORDERS && !articles.isEmpty(); i++) {
            // Piu' ordini nei giorni recenti, cosi' il confronto con il mese prima dice qualcosa.
            int daysAgo = (int) Math.round(DAYS * Math.pow(1 - i / (double) ORDERS, 1.3));
            try {
                place(BUYERS.get(random.nextInt(BUYERS.size())), articles, random, daysAgo);
                placed++;
            } catch (BusinessRuleException e) {
                // Merce finita o tariffa non prevista: un ordine di esempio in meno.
                log.debug("Ordine di esempio saltato: {}", e.getMessage());
            }
        }
        log.info("Creati {} ordini di esempio nel negozio demo", placed);
    }

    private void place(Buyer buyer, List<UUID> articles, Random random, int daysAgo) {
        String cart = carts.create(DOMAIN, new CartCreateRequest("EUR", "it")).token();
        int different = 1 + random.nextInt(3);
        for (int n = 0; n < different; n++) {
            carts.setLine(DOMAIN, cart, articles.get(random.nextInt(articles.size())), 1 + random.nextInt(2));
        }
        checkout.start(DOMAIN, cart);
        UUID rate = checkout.quote(
                        DOMAIN,
                        cart,
                        new CheckoutQuoteRequest(
                                DeliveryMethod.SHIPPING, buyer.address().country(), null, null, null, null, null))
                .shippingRateId();
        OrderResponse order = checkout.place(
                DOMAIN,
                cart,
                new PlaceOrderRequest(
                        buyer.email(),
                        buyer.firstName(),
                        buyer.lastName(),
                        null,
                        DeliveryMethod.SHIPPING,
                        buyer.address(),
                        rate,
                        null,
                        "PAYMENT_BANK_TRANSFER",
                        null,
                        null,
                        true,
                        null,
                        null),
                null);
        orders.markPaid(order.id());
        backdate(order, daysAgo, random.nextInt(600));
    }

    /** Le API datano tutto ad adesso: solo per i dati di esempio la data si cambia nel database. */
    private void backdate(OrderResponse order, int daysAgo, int minutes) {
        if (daysAgo == 0) {
            return;
        }
        Timestamp when =
                Timestamp.from(clock.instant().minus(Duration.ofDays(daysAgo)).minus(Duration.ofMinutes(minutes)));
        jdbc.sql("update shop_order set placed_at = :when, paid_at = :when where id = :id")
                .param("when", when)
                .param("id", order.id())
                .update();
        jdbc.sql("update inventory_movement set created_at = :when where tenant_id = :tenant and reference = :number")
                .param("when", when)
                .param("tenant", TenantContext.require())
                .param("number", order.number())
                .update();
    }

    private void createQuotes() {
        UUID storefront = storefronts.list().getFirst().id();
        LocalDate validUntil = LocalDate.now(clock).plusDays(14);
        Buyer salon = BUYERS.getFirst();
        List<QuoteLineRequest> lines = new ArrayList<>();
        variants.search("SPAZZOLA-TERMICA-43", 0, 1)
                .items()
                .forEach(brush -> lines.add(new QuoteLineRequest(
                        brush.id(),
                        null,
                        brush.title(),
                        brush.label(),
                        3,
                        brush.price(),
                        BigDecimal.TEN,
                        BigDecimal.ZERO,
                        brush.vatRate(),
                        true,
                        false,
                        null)));
        lines.add(new QuoteLineRequest(
                null,
                "POLTRONA-SU-MISURA",
                "Poltrona da lavoro su misura",
                null,
                2,
                new BigDecimal("390.00"),
                BigDecimal.ZERO,
                new BigDecimal("35.00"),
                new BigDecimal("22"),
                true,
                true,
                new BigDecimal("240.00")));
        QuoteResponse sent = quotes.create(quote(storefront, salon, validUntil, QuotePaymentMode.ACCEPT_FIRST, lines));
        quotes.send(sent.id());
        quotes.create(quote(storefront, BUYERS.get(4), validUntil, QuotePaymentMode.PAY_NOW, lines.subList(0, 1)));
    }

    private static QuoteRequest quote(
            UUID storefront, Buyer buyer, LocalDate validUntil, QuotePaymentMode mode, List<QuoteLineRequest> lines) {
        return new QuoteRequest(
                storefront,
                "it",
                "EUR",
                buyer.email(),
                buyer.firstName(),
                buyer.lastName(),
                null,
                validUntil,
                mode,
                "Come d'accordo, ecco la nostra proposta.",
                null,
                lines);
    }
}
