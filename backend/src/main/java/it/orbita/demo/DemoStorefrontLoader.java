package it.orbita.demo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.dto.MenuNode;
import it.orbita.ecommerce.dto.StorefrontRequest;
import it.orbita.ecommerce.dto.TestimonialRequest;
import it.orbita.ecommerce.model.MenuItemType;
import it.orbita.ecommerce.service.ExchangeRateService;
import it.orbita.ecommerce.service.MenuAdminService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.ecommerce.service.TestimonialAdminService;
import it.orbita.product.dto.PublicCategory;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

/**
 * Con il profilo "demo" aggiunge al negozio demo la sua vetrina (insegna, menu, footer, opinioni e
 * cambi di prova). Gira dopo il negozio e si aggiunge anche a uno creato prima che esistesse.
 */
@Component
@Profile("demo")
@Order(3)
class DemoStorefrontLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoStorefrontLoader.class);

    private final TenantService tenants;
    private final StorefrontAdminService storefronts;
    private final MenuAdminService menus;
    private final TestimonialAdminService testimonials;
    private final ExchangeRateService rates;
    private final PublicCatalogService publicCatalog;

    DemoStorefrontLoader(
            TenantService tenants,
            StorefrontAdminService storefronts,
            MenuAdminService menus,
            TestimonialAdminService testimonials,
            ExchangeRateService rates,
            PublicCatalogService publicCatalog) {
        this.tenants = tenants;
        this.storefronts = storefronts;
        this.menus = menus;
        this.testimonials = testimonials;
        this.rates = rates;
        this.publicCatalog = publicCatalog;
    }

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .ifPresent(shopId -> {
                    // Cambi di prova per le valute che la BCE non ha ancora fornito (es. senza rete).
                    Map<String, BigDecimal> demo = new LinkedHashMap<>();
                    Map.of("USD", "1.08", "GBP", "0.85", "CHF", "0.95").forEach((currency, rate) -> {
                        if (!rates.supports(currency)) {
                            demo.put(currency, new BigDecimal(rate));
                        }
                    });
                    if (!demo.isEmpty()) {
                        rates.store(demo, LocalDate.now(), "DEMO");
                    }
                    TenantContext.runAs(shopId, this::populate);
                });
    }

    /** Un'insegna raggiungibile da localhost, con menu, footer, opinioni e prezzi in dollari fissati a mano. */
    private void populate() {
        if (!storefronts.list().isEmpty()) {
            return;
        }
        UUID id = storefronts
                .create(new StorefrontRequest(
                        "Negozio Demo",
                        true,
                        "shop",
                        "it",
                        Set.of("it", "en"),
                        "EUR",
                        Set.of("EUR", "USD", "GBP"),
                        "Negozio Demo S.r.l.",
                        "IT01234567890",
                        "Corso Italia 10, 20122 Milano",
                        "info@negozio-demo.example",
                        "+39 02 7654321",
                        "Spedizioni in tutta Europa. Reso gratuito entro 14 giorni."))
                .id();
        storefronts.addDomain(id, "localhost");
        List<PublicCategory> categories = publicCatalog.categories("it");
        UUID clothing = categoryId(categories, "Abbigliamento");
        UUID accessories = categoryId(categories, "Accessori");
        menus.replace(
                id,
                List.of(
                        new MenuNode(MenuItemType.HOME, null, null, Map.of("it", "Home", "en", "Home"), List.of()),
                        new MenuNode(
                                MenuItemType.CATEGORY,
                                clothing,
                                null,
                                Map.of("it", "Abbigliamento", "en", "Clothing"),
                                List.of(new MenuNode(
                                        MenuItemType.CATEGORY,
                                        categoryId(categories, "T-shirt"),
                                        null,
                                        Map.of("it", "T-shirt", "en", "T-shirts"),
                                        List.of()))),
                        new MenuNode(
                                MenuItemType.CATEGORY,
                                accessories,
                                null,
                                Map.of("it", "Accessori", "en", "Accessories"),
                                List.of())));
        testimonials.create(
                id,
                new TestimonialRequest(
                        "Giulia R.",
                        "Cliente da 2 anni",
                        "Qualita' ottima e spedizione velocissima.",
                        5,
                        "it",
                        1,
                        true));
        testimonials.create(
                id,
                new TestimonialRequest(
                        "Marco T.", null, "La t-shirt veste benissimo, la ricomprero'.", 5, "it", 2, true));
        testimonials.create(
                id,
                new TestimonialRequest("Emma W.", "Customer", "Great quality and fast delivery.", 4, "en", 3, true));
        log.info("Insegna demo creata, raggiungibile da http://localhost:4200/shop");
    }

    private static UUID categoryId(List<PublicCategory> categories, String name) {
        return categories.stream()
                .filter(category -> category.name().equals(name))
                .map(PublicCategory::id)
                .findFirst()
                .orElseThrow();
    }
}
