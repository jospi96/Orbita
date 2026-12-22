package it.orbita.demo;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import it.orbita.ecommerce.dto.DiscountCodeDto;
import it.orbita.ecommerce.dto.ShopQuery;
import it.orbita.ecommerce.service.DiscountAdminService;
import it.orbita.ecommerce.service.QuoteService;
import it.orbita.ecommerce.service.ReviewService;
import it.orbita.ecommerce.service.ShippingAdminService;
import it.orbita.ecommerce.service.ShopService;
import it.orbita.extension.service.ExtensionService;
import it.orbita.inventory.service.PurchaseOrderService;
import it.orbita.inventory.service.ReorderService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.SupplierService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.marketing.service.CampaignService;
import it.orbita.marketing.service.CartReminderService;
import it.orbita.marketing.service.MarketingContactService;
import it.orbita.product.dto.PublicSearch.PublicSort;
import it.orbita.report.dto.DashboardResponse;
import it.orbita.report.dto.ReportQuery;
import it.orbita.report.service.DashboardService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;

/** I dati demo partono senza errori e il negozio demo ha magazzino, fornitori e riordino. */
@SpringBootTest
@ActiveProfiles({"test", "demo"})
class DemoDataIntegrationTest {

    @Autowired
    TenantService tenants;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    ReorderService reorder;

    @Autowired
    SupplierService suppliers;

    @Autowired
    PurchaseOrderService purchaseOrders;

    @Autowired
    ShopService shop;

    @Autowired
    ShippingAdminService shipping;

    @Autowired
    DiscountAdminService discounts;

    @Autowired
    ExtensionService extensions;

    @Autowired
    DashboardService dashboards;

    @Autowired
    QuoteService quotes;

    @Autowired
    ReviewService reviews;

    @Autowired
    MarketingContactService marketingContacts;

    @Autowired
    CampaignService campaigns;

    @Autowired
    CartReminderService cartReminders;

    @Test
    void theDemoShopIsReadyForCheckout() {
        UUID shopId = tenants.findAll().stream()
                .filter(t -> t.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .orElseThrow();
        TenantContext.runAs(shopId, () -> {
            assertThat(shipping.zones()).hasSize(2);
            assertThat(shipping.pickupPoints()).hasSize(1);
            assertThat(extensions.isEnabled("PAYMENT_BANK_TRANSFER")).isTrue();
            assertThat(extensions.isEnabled("PAYMENT_CASH_ON_DELIVERY")).isTrue();
            assertThat(discounts.codes()).extracting(DiscountCodeDto::code).containsExactly("BENVENUTO10");
        });
    }

    @Test
    void theDemoShopHasStockSuppliersAndSomethingToReorder() {
        UUID shop = tenants.findAll().stream()
                .filter(t -> t.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .orElseThrow();
        TenantContext.runAs(shop, () -> {
            assertThat(warehouses.list()).hasSize(3);
            assertThat(stock.summary().value()).isPositive();
            assertThat(reorder.report().rows()).isNotEmpty();
            assertThat(suppliers.list()).hasSizeGreaterThanOrEqualTo(6);
            assertThat(purchaseOrders.list(null)).hasSize(2);
        });
    }

    @Test
    void theDemoShopHasAStorefrontWithMenuFooterAndTestimonials() {
        UUID shopId = tenants.findAll().stream()
                .filter(t -> t.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .orElseThrow();
        TenantContext.runAs(shopId, () -> {
            var storefront = shop.storefront("localhost", "it", null);
            assertThat(storefront.menu()).hasSize(3);
            assertThat(storefront.footer().vatId()).isEqualTo("IT01234567890");
            // Due scritte dall'azienda e tre recensioni scelte per la home.
            assertThat(storefront.testimonials()).hasSize(5);
            assertThat(shop.products(
                                    "localhost",
                                    new ShopQuery(
                                            null,
                                            null,
                                            null,
                                            java.util.Set.of(),
                                            null,
                                            null,
                                            PublicSort.TITLE,
                                            "it",
                                            "USD",
                                            0,
                                            24))
                            .items())
                    .isNotEmpty();
        });
    }

    @Test
    void theDemoShopHasPastSalesForTheChartsAndTwoQuotes() {
        UUID shopId = tenants.findAll().stream()
                .filter(t -> t.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .orElseThrow();
        TenantContext.runAs(shopId, () -> {
            DashboardResponse month = dashboards.dashboard(new ReportQuery(null, null, null, null));
            assertThat(month.current().orders()).isGreaterThan(10);
            assertThat(month.previous().orders()).isGreaterThan(3);
            assertThat(month.current().margin()).isPositive();
            assertThat(month.countries()).hasSizeGreaterThan(1);
            assertThat(quotes.search(null, null, 0, 10).total()).isEqualTo(2);
        });
    }

    @Test
    void theDemoShopHasReviewsSubscribersAndARememberedCart() {
        UUID shopId = tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals("Negozio Demo"))
                .map(TenantResponse::id)
                .findFirst()
                .orElseThrow();
        TenantContext.runAs(shopId, () -> {
            assertThat(reviews.search(null, 0, 10).total()).isEqualTo(6);
            assertThat(reviews.search(null, 0, 10).pending()).isEqualTo(1);
            assertThat(marketingContacts.search(null, null, 0, 10).subscribed()).isEqualTo(4);
            assertThat(campaigns.list()).hasSize(1);
            assertThat(cartReminders.search(0, 10).total()).isEqualTo(1);
        });
    }
}
