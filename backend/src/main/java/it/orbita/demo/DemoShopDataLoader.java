package it.orbita.demo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.ThresholdRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.ReservationService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.SupplierService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.product.dto.AttributeSelection;
import it.orbita.product.dto.AttributeValueRequest;
import it.orbita.product.dto.BrandRequest;
import it.orbita.product.dto.CatalogSettingsRequest;
import it.orbita.product.dto.GenerateVariantsRequest;
import it.orbita.product.dto.ProductAttributeRequest;
import it.orbita.product.dto.ProductCategoryRequest;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductStatusRequest;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.BrandService;
import it.orbita.product.service.CatalogSettingsService;
import it.orbita.product.service.ProductAttributeService;
import it.orbita.product.service.ProductCategoryService;
import it.orbita.product.service.ProductService;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

/**
 * Con il profilo "demo" crea un'azienda di commercio con un piccolo catalogo, separata dal salone
 * demo, per provare l'e-commerce. Gira dopo il salone, che si crea solo su database vuoto.
 */
@Component
@Profile("demo")
@Order(2)
class DemoShopDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoShopDataLoader.class);
    static final String DEMO_SHOP = "Negozio Demo";

    private final TenantService tenants;
    private final UserService users;
    private final CatalogSettingsService catalogSettings;
    private final BrandService brands;
    private final ProductAttributeService attributes;
    private final ProductCategoryService categories;
    private final ProductService products;
    private final VariantLookupService variants;
    private final WarehouseService warehouses;
    private final StockService stock;
    private final SupplierService suppliers;
    private final ReservationService reservations;

    DemoShopDataLoader(
            TenantService tenants,
            UserService users,
            CatalogSettingsService catalogSettings,
            BrandService brands,
            ProductAttributeService attributes,
            ProductCategoryService categories,
            ProductService products,
            VariantLookupService variants,
            WarehouseService warehouses,
            StockService stock,
            SupplierService suppliers,
            ReservationService reservations) {
        this.tenants = tenants;
        this.users = users;
        this.catalogSettings = catalogSettings;
        this.brands = brands;
        this.attributes = attributes;
        this.categories = categories;
        this.products = products;
        this.variants = variants;
        this.warehouses = warehouses;
        this.stock = stock;
        this.suppliers = suppliers;
        this.reservations = reservations;
    }

    @Override
    public void run(ApplicationArguments args) {
        UUID shopId = tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .orElse(null);
        if (shopId == null) {
            shopId = tenants.create(new CreateTenantRequest(DEMO_SHOP, Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                    .id();
            TenantContext.runAs(shopId, this::populate);
            log.info("Azienda demo e-commerce creata: {}. Account: admin@negozio-demo.it / Demo-admin-2026", shopId);
        }
        // Il magazzino si aggiunge anche a un negozio demo creato prima che esistesse.
        TenantContext.runAs(shopId, this::populateInventory);
    }

    private void populateInventory() {
        if (!warehouses.list().isEmpty()) {
            return;
        }
        UUID central = warehouses
                .create(new WarehouseRequest("Magazzino centrale", "Via Roma 1, Milano", true, 1, true))
                .id();
        UUID store = warehouses
                .create(new WarehouseRequest("Negozio", "Corso Italia 10, Milano", true, 2, true))
                .id();
        UUID depot = warehouses
                .create(new WarehouseRequest("Deposito esterno", null, false, 3, true))
                .id();
        List<VariantSummary> all = variants.search(null, 0, 100).items();
        int i = 0;
        for (VariantSummary variant : all) {
            if (variant.productType() != ProductType.PHYSICAL || !variant.active()) {
                continue;
            }
            i++;
            receive(central, variant.id(), 3 + i % 5, "7.50");
            receive(store, variant.id(), i % 3, "7.50");
            if (!variant.productCode().startsWith("TSHIRT")) {
                receive(depot, variant.id(), 20, "4.90");
            }
            stock.updateThreshold(variant.id(), new ThresholdRequest(3));
        }
        populateSuppliers(all);
        log.info("Magazzini e fornitori demo creati per il negozio demo");
    }

    /** Fornitori con i loro articoli e qualche vendita, cosi' il riordino ha qualcosa da proporre. */
    private void populateSuppliers(List<VariantSummary> all) {
        UUID textiles = suppliers
                .create(new SupplierRequest(
                        "Tessuti Lombardi", "ordini@tessuti-lombardi.example", "+39 02 1234567", null, null, true))
                .id();
        UUID lumen = suppliers
                .create(new SupplierRequest("Lumen Srl", "acquisti@lumen.example", null, null, null, true))
                .id();
        int sold = 0;
        for (VariantSummary variant : all) {
            if (variant.productType() != ProductType.PHYSICAL || !variant.active()) {
                continue;
            }
            boolean tshirt = variant.productCode().startsWith("TSHIRT");
            suppliers.saveItem(new SupplierItemRequest(
                    tshirt ? textiles : lumen,
                    variant.id(),
                    (tshirt ? "TL-" : "LU-") + variant.code(),
                    new BigDecimal(tshirt ? "6.50" : "5.00"),
                    tshirt ? 10 : 14,
                    true));
            if (sold < 3) {
                sold++;
                var reservation = reservations.reserve(new ReservationRequest(
                        "demo-" + variant.code(), List.of(new ReservationLineRequest(variant.id(), 3))));
                reservations.confirm(reservation.id(), "DEMO-" + sold);
            }
        }
    }

    private void receive(UUID warehouse, UUID variant, int quantity, String cost) {
        if (quantity > 0) {
            stock.record(new MovementRequest(
                    MovementType.RECEIPT,
                    warehouse,
                    variant,
                    quantity,
                    new BigDecimal(cost),
                    "Carico iniziale demo",
                    null,
                    null,
                    null));
        }
    }

    private void populate() {
        users.addMember(new CreateUserRequest(
                "admin@negozio-demo.it", "Amministratore negozio", "Demo-admin-2026", Set.of(SystemRole.ADMIN)));
        catalogSettings.update(new CatalogSettingsRequest("it", Set.of("it", "en")));

        UUID wear = brands.create(new BrandRequest("Orbita Wear")).id();
        UUID lumen = brands.create(new BrandRequest("Lumen")).id();

        UUID size = attributes.create(new ProductAttributeRequest("Taglia", 1)).id();
        List<UUID> sizes = List.of(
                attributes.addValue(size, new AttributeValueRequest("S", 1)).id(),
                attributes.addValue(size, new AttributeValueRequest("M", 2)).id(),
                attributes.addValue(size, new AttributeValueRequest("L", 3)).id());
        UUID color = attributes.create(new ProductAttributeRequest("Colore", 2)).id();
        List<UUID> colors = List.of(
                attributes
                        .addValue(color, new AttributeValueRequest("Bianco", 1))
                        .id(),
                attributes.addValue(color, new AttributeValueRequest("Nero", 2)).id());

        UUID clothing = categories
                .create(new ProductCategoryRequest("Abbigliamento", null, 1))
                .id();
        UUID tshirts = categories
                .create(new ProductCategoryRequest("T-shirt", clothing, 1))
                .id();
        UUID accessories = categories
                .create(new ProductCategoryRequest("Accessori", null, 2))
                .id();
        UUID digital = categories
                .create(new ProductCategoryRequest("Contenuti digitali", null, 3))
                .id();

        UUID tshirt = products.create(new ProductRequest(
                        "TSHIRT-BASIC",
                        ProductType.PHYSICAL,
                        wear,
                        new BigDecimal("22"),
                        null,
                        Set.of(tshirts),
                        List.of(
                                new TranslationDto("it", "T-shirt basic", "Cotone biologico, vestibilita' regolare."),
                                new TranslationDto("en", "Basic T-shirt", "Organic cotton, regular fit.")),
                        null,
                        null))
                .id();
        products.generateVariants(
                tshirt,
                new GenerateVariantsRequest(
                        List.of(new AttributeSelection(size, sizes), new AttributeSelection(color, colors)),
                        new BigDecimal("19.90")));
        products.changeStatus(tshirt, new ProductStatusRequest(ProductStatus.PUBLISHED));

        UUID bottle = products.create(new ProductRequest(
                        "BORRACCIA-500",
                        ProductType.PHYSICAL,
                        lumen,
                        new BigDecimal("22"),
                        null,
                        Set.of(accessories),
                        List.of(new TranslationDto("it", "Borraccia termica 500 ml", null)),
                        new BigDecimal("12.50"),
                        "8001234567890"))
                .id();
        products.changeStatus(bottle, new ProductStatusRequest(ProductStatus.PUBLISHED));

        products.create(new ProductRequest(
                "GUIDA-PDF",
                ProductType.VIRTUAL,
                null,
                new BigDecimal("22"),
                null,
                Set.of(digital),
                List.of(
                        new TranslationDto("it", "Guida alla cura dei tessuti (PDF)", null),
                        new TranslationDto("en", "Fabric care guide (PDF)", null)),
                new BigDecimal("9.90"),
                null));
    }
}
