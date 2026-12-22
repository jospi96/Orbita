package it.orbita.demo;

import java.sql.Timestamp;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.dto.CartContactRequest;
import it.orbita.ecommerce.dto.CartCreateRequest;
import it.orbita.ecommerce.dto.ShopCart;
import it.orbita.ecommerce.service.ShopCartService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.marketing.dto.CampaignRequest;
import it.orbita.marketing.dto.MarketingSettingsDto;
import it.orbita.marketing.dto.NewsletterSubscribeRequest;
import it.orbita.marketing.service.CampaignService;
import it.orbita.marketing.service.CartReminderService;
import it.orbita.marketing.service.MarketingSettingsService;
import it.orbita.marketing.service.NewsletterService;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.dto.UpdateModulesRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

/**
 * Con il profilo "demo" mostra il marketing del negozio demo: iscritti alla newsletter, una
 * bozza e un carrello recuperato. Una volta sola, e senza email ai clienti inventati.
 */
@Component
@Profile("demo")
@Order(8)
class DemoMarketingLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoMarketingLoader.class);
    private static final String DOMAIN = "localhost";
    private static final String EMAIL_DOMAIN = "@clienti-demo.example";

    private final TenantService tenants;
    private final NewsletterService newsletter;
    private final CampaignService campaigns;
    private final CartReminderService reminders;
    private final MarketingSettingsService settings;
    private final ShopCartService carts;
    private final StorefrontAdminService storefronts;
    private final VariantLookupService variants;
    private final JdbcClient jdbc;

    DemoMarketingLoader(
            TenantService tenants,
            NewsletterService newsletter,
            CampaignService campaigns,
            CartReminderService reminders,
            MarketingSettingsService settings,
            ShopCartService carts,
            StorefrontAdminService storefronts,
            VariantLookupService variants,
            JdbcClient jdbc) {
        this.tenants = tenants;
        this.newsletter = newsletter;
        this.campaigns = campaigns;
        this.reminders = reminders;
        this.settings = settings;
        this.carts = carts;
        this.storefronts = storefronts;
        this.variants = variants;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .findFirst()
                .ifPresent(shop -> {
                    enableModule(shop);
                    TenantContext.runAs(shop.id(), this::populate);
                });
    }

    /** Anche per un negozio demo creato prima che il modulo esistesse. */
    private void enableModule(TenantResponse shop) {
        if (!shop.modules().contains(ModuleCode.MARKETING)) {
            Set<ModuleCode> modules = new HashSet<>(shop.modules());
            modules.add(ModuleCode.MARKETING);
            tenants.updateModules(shop.id(), new UpdateModulesRequest(modules));
        }
    }

    private void populate() {
        if (!campaigns.list().isEmpty()) {
            return;
        }
        subscribeCustomers();
        writeNewsletter();
        abandonCart();
        jdbc.sql("delete from notification where tenant_id = :tenant and recipient_email like :demo")
                .param("tenant", TenantContext.require())
                .param("demo", "%" + EMAIL_DOMAIN)
                .update();
        log.info("Iscritti e newsletter di esempio nel negozio demo");
    }

    private void subscribeCustomers() {
        for (String name : List.of("Giulia", "Marco", "Sara", "Paolo", "Elena")) {
            newsletter.subscribe(
                    DOMAIN,
                    new NewsletterSubscribeRequest(
                            name.toLowerCase(Locale.ITALIAN) + EMAIL_DOMAIN, name, "it", false, true),
                    "demo");
        }
        // Elena non ha ancora aperto l'email di conferma.
        jdbc.sql("select token from marketing_contact where tenant_id = :tenant and first_name <> 'Elena'")
                .param("tenant", TenantContext.require())
                .query(String.class)
                .list()
                .forEach(newsletter::confirm);
    }

    private void writeNewsletter() {
        List<UUID> products = Stream.of("SHAMPOO-NUTRI-250", "OLIO-ARGAN-100")
                .flatMap(code -> variants.search(code, 0, 1).items().stream())
                .map(VariantSummary::productId)
                .distinct()
                .toList();
        campaigns.create(new CampaignRequest(
                storefronts.list().getFirst().id(),
                "Le novità di gennaio",
                "Ciao {nome},\n\nil nuovo anno comincia con due prodotti che i nostri clienti ricomprano sempre."
                        + "\n\nCon il codice BENVENUTO10 il primo ordine costa il 10% in meno.",
                "it",
                products));
    }

    /** Un carrello lasciato da qualche ora e il suo promemoria. */
    private void abandonCart() {
        MarketingSettingsDto rules = settings.get();
        settings.update(new MarketingSettingsDto(rules.newsletterEnabled(), true, 4, null, null));
        ShopCart cart = carts.create(DOMAIN, new CartCreateRequest("EUR", "it"));
        boolean filled = Stream.of("PHON-PRO-2200", "SHAMPOO-NUTRI-250", "PETTINE-CARBONIO", "OLIO-ARGAN-100")
                .flatMap(code -> variants.search(code, 0, 1).items().stream())
                .anyMatch(variant -> add(cart, variant));
        if (!filled) {
            return;
        }
        carts.setContact(DOMAIN, cart.token(), new CartContactRequest(true, "sara" + EMAIL_DOMAIN, "Sara"), "demo");
        jdbc.sql("update shop_cart set expires_at = :expiry where token = :token")
                .param("expiry", Timestamp.from(cart.expiresAt().minus(Duration.ofHours(5))))
                .param("token", cart.token())
                .update();
        reminders.sendDue();
    }

    /** Vero se l'articolo e' ancora disponibile: gli ordini di esempio possono averlo esaurito. */
    private boolean add(ShopCart cart, VariantSummary variant) {
        try {
            carts.setLine(DOMAIN, cart.token(), variant.id(), 1);
            return true;
        } catch (BusinessRuleException e) {
            return false;
        }
    }
}
