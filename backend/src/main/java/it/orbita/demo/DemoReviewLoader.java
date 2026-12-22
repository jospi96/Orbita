package it.orbita.demo;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.dto.OrderQuery;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.OrderSettingsDto;
import it.orbita.ecommerce.dto.OrderSummaryResponse;
import it.orbita.ecommerce.dto.ReviewResponse;
import it.orbita.ecommerce.dto.ReviewSubmitRequest;
import it.orbita.ecommerce.dto.ReviewUpdateRequest;
import it.orbita.ecommerce.dto.ShipmentRequest;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.model.ReviewStatus;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.ecommerce.service.OrderFulfillmentService;
import it.orbita.ecommerce.service.OrderSettingsService;
import it.orbita.ecommerce.service.ReviewService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

/** Con il profilo "demo" spedisce qualche ordine del negozio demo e ne scrive le recensioni, una volta sola. */
@Component
@Profile("demo")
@Order(7)
class DemoReviewLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoReviewLoader.class);
    private static final String DOMAIN = "localhost";
    private static final String EMAIL_DOMAIN = "@clienti-demo.example";

    /** Recensione inventata per un ordine gia' spedito. */
    private record Opinion(int rating, String title, String body) {}

    private static final List<Opinion> OPINIONS = List.of(
            new Opinion(5, "Lo ricompro", "Prodotto professionale, consegna in due giorni."),
            new Opinion(4, "Molto buono", "Fa quello che promette. La confezione potrebbe essere più grande."),
            new Opinion(5, "Finalmente", "Lo cercavo da tempo e il prezzo è giusto."),
            new Opinion(3, "Nella media", "Va bene, ma mi aspettavo un profumo più leggero."),
            new Opinion(5, "Consigliato", "Lo usiamo ogni giorno in salone e i clienti chiedono dove comprarlo."),
            new Opinion(2, "Arrivato ammaccato", "Il prodotto è buono, la scatola era rovinata."));

    private final TenantService tenants;
    private final OrderAdminService orders;
    private final OrderFulfillmentService fulfillment;
    private final OrderSettingsService orderSettings;
    private final ReviewService reviews;

    DemoReviewLoader(
            TenantService tenants,
            OrderAdminService orders,
            OrderFulfillmentService fulfillment,
            OrderSettingsService orderSettings,
            ReviewService reviews) {
        this.tenants = tenants;
        this.orders = orders;
        this.fulfillment = fulfillment;
        this.orderSettings = orderSettings;
        this.reviews = reviews;
    }

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .ifPresent(shopId -> TenantContext.runAs(shopId, this::populate));
    }

    /** I clienti sono inventati: durante il caricamento non partono avvisi. */
    private void populate() {
        if (reviews.search(null, 0, 1).total() > 0) {
            return;
        }
        OrderSettingsDto usual = orderSettings.get();
        orderSettings.update(DemoSalesLoader.withMessages(usual, false));
        try {
            writeReviews();
        } finally {
            orderSettings.update(DemoSalesLoader.withMessages(usual, usual.notifyEmail()));
        }
        log.info("Recensioni di esempio nel negozio demo");
    }

    private void writeReviews() {
        List<OrderSummaryResponse> paid = orders.search(
                        OrderQuery.of(OrderStatus.PAID, EMAIL_DOMAIN), 0, OPINIONS.size())
                .items();
        for (int i = 0; i < paid.size(); i++) {
            OrderResponse order = orders.get(paid.get(i).id());
            fulfillment.ship(order.id(), new ShipmentRequest("Corriere Demo", "DEMO" + (1000 + i), null));
            Opinion opinion = OPINIONS.get(i);
            reviews.submit(
                    DOMAIN,
                    order.token(),
                    new ReviewSubmitRequest(
                            order.lines().getFirst().productCode(),
                            opinion.rating(),
                            opinion.title(),
                            opinion.body(),
                            null));
        }
        List<ReviewResponse> written =
                reviews.search(ReviewStatus.PENDING, 0, OPINIONS.size()).items();
        for (ReviewResponse review : written) {
            if (review.rating() == 2) {
                continue; // resta da approvare
            }
            boolean best = review.rating() == 5;
            reviews.update(
                    review.id(),
                    new ReviewUpdateRequest(
                            ReviewStatus.PUBLISHED,
                            review.rating() == 3 ? "Grazie! Prova la linea senza profumo." : null,
                            best));
        }
    }
}
