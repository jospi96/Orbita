package it.orbita.demo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.dto.CustomOrderStatusDto;
import it.orbita.ecommerce.dto.DiscountCodeDto;
import it.orbita.ecommerce.dto.OrderSettingsDto;
import it.orbita.ecommerce.dto.PickupPointRequest;
import it.orbita.ecommerce.dto.ShippingRateDto;
import it.orbita.ecommerce.dto.ShippingZoneRequest;
import it.orbita.ecommerce.model.DiscountType;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.model.ShippingRateBasis;
import it.orbita.ecommerce.service.DiscountAdminService;
import it.orbita.ecommerce.service.OrderSettingsService;
import it.orbita.ecommerce.service.ShippingAdminService;
import it.orbita.extension.dto.UpdateExtensionRequest;
import it.orbita.extension.service.ExtensionService;
import it.orbita.inventory.dto.WarehouseResponse;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

/**
 * Con il profilo "demo" prepara il checkout del negozio demo: zone e tariffe di spedizione, ritiro
 * in negozio, bonifico e pagamento alla consegna attivi. Si aggiunge anche a un negozio demo esistente.
 */
@Component
@Profile("demo")
@Order(4)
class DemoCheckoutLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoCheckoutLoader.class);

    private final TenantService tenants;
    private final ShippingAdminService shipping;
    private final WarehouseService warehouses;
    private final ExtensionService extensions;
    private final DiscountAdminService discounts;
    private final OrderSettingsService orderSettings;

    DemoCheckoutLoader(
            TenantService tenants,
            ShippingAdminService shipping,
            WarehouseService warehouses,
            ExtensionService extensions,
            DiscountAdminService discounts,
            OrderSettingsService orderSettings) {
        this.orderSettings = orderSettings;
        this.discounts = discounts;
        this.tenants = tenants;
        this.shipping = shipping;
        this.warehouses = warehouses;
        this.extensions = extensions;
    }

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .ifPresent(shopId -> TenantContext.runAs(shopId, () -> {
                    populate();
                    populateDiscounts();
                    populateOrderRules();
                }));
    }

    private void populate() {
        if (!shipping.zones().isEmpty()) {
            return;
        }
        shipping.createZone(new ShippingZoneRequest(
                "Italia",
                1,
                false,
                true,
                Set.of("IT", "SM", "VA"),
                List.of(
                        rate("Standard (2-4 giorni)", ShippingRateBasis.FLAT, "6.90", "59", 1),
                        rate("Express (24 ore)", ShippingRateBasis.FLAT, "12.90", null, 2))));
        shipping.createZone(new ShippingZoneRequest(
                "Europa",
                2,
                false,
                true,
                Set.of("AT", "BE", "DE", "ES", "FR", "IE", "LU", "NL", "PT"),
                List.of(rate("Europa (4-7 giorni)", ShippingRateBasis.FLAT, "14.90", "120", 1))));
        warehouses.list().stream()
                .filter(warehouse -> warehouse.name().equals("Negozio"))
                .map(WarehouseResponse::id)
                .findFirst()
                .ifPresent(store -> shipping.createPickupPoint(new PickupPointRequest(
                        store,
                        "Ritiro in negozio",
                        "Corso Italia 10, 20122 Milano",
                        "Lun-Sab 10:00-19:30",
                        BigDecimal.ZERO,
                        1,
                        true)));
        extensions.update(
                "PAYMENT_BANK_TRANSFER",
                new UpdateExtensionRequest(
                        true,
                        Map.of(
                                "beneficiary", "Negozio Demo S.r.l.",
                                "iban", "IT60X0542811101000000123456",
                                "bank", "Banca Demo")));
        extensions.update("PAYMENT_CASH_ON_DELIVERY", new UpdateExtensionRequest(true, Map.of("fee", "3.00")));
        log.info("Spedizioni, ritiro in negozio, bonifico e contrassegno attivi nel negozio demo");
    }

    private void populateDiscounts() {
        if (!discounts.codes().isEmpty()) {
            return;
        }
        discounts.createCode(new DiscountCodeDto(
                null,
                "BENVENUTO10",
                "10% sul primo ordine",
                DiscountType.PERCENT,
                BigDecimal.TEN,
                null,
                null,
                null,
                null,
                1,
                true,
                0));
        log.info("Codice sconto BENVENUTO10 attivo nel negozio demo");
    }

    private void populateOrderRules() {
        if (!orderSettings.statuses().isEmpty()) {
            return;
        }
        orderSettings.createStatus(
                new CustomOrderStatusDto(null, "In confezionamento", OrderStatus.PROCESSING, "#c77700", true, 1, true));
        OrderSettingsDto rules = orderSettings.get();
        orderSettings.update(new OrderSettingsDto(
                rules.returnsEnabled(),
                rules.returnDays(),
                rules.refundShipping(),
                "Spedisci il pacco a Negozio Demo, Corso Italia 10, 20122 Milano, scrivendo il numero del reso.",
                rules.accountsEnabled(),
                rules.googleClientId(),
                rules.notifyEmail(),
                rules.notifySms(),
                rules.notifyWhatsapp()));
        log.info("Stato \"In confezionamento\" e istruzioni per i resi nel negozio demo");
    }

    private static ShippingRateDto rate(
            String name, ShippingRateBasis basis, String price, String freeAbove, int position) {
        return new ShippingRateDto(
                null,
                name,
                basis,
                null,
                null,
                new BigDecimal(price),
                freeAbove == null ? null : new BigDecimal(freeAbove),
                position,
                true);
    }
}
