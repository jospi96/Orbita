package it.orbita.demo;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.PurchaseOrderLineRequest;
import it.orbita.inventory.dto.PurchaseOrderRequest;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.ThresholdRequest;
import it.orbita.inventory.dto.WarehouseResponse;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.PurchaseOrderService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.SupplierService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.product.dto.BrandRequest;
import it.orbita.product.dto.ProductCategoryRequest;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductStatusRequest;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.BrandService;
import it.orbita.product.service.ProductCategoryService;
import it.orbita.product.service.ProductService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

/**
 * Pacchetto di dati di prova piu' ricco per il negozio demo: articoli di cura dei capelli,
 * strumenti e accessori, con fornitori, listini, giacenze, soglie e ordini ai fornitori. Si aggiunge
 * anche a un negozio demo creato prima, una volta sola (lo riconosce dal fornitore principale).
 */
@Component
@Profile("demo")
@Order(5)
class DemoCatalogPackLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoCatalogPackLoader.class);
    static final String MAIN_SUPPLIER = "Bellezza Pro Distribuzione";

    private final TenantService tenants;
    private final BrandService brands;
    private final ProductCategoryService categories;
    private final ProductService products;
    private final WarehouseService warehouses;
    private final StockService stock;
    private final SupplierService suppliers;
    private final PurchaseOrderService purchaseOrders;
    private final Clock clock;

    DemoCatalogPackLoader(
            TenantService tenants,
            BrandService brands,
            ProductCategoryService categories,
            ProductService products,
            WarehouseService warehouses,
            StockService stock,
            SupplierService suppliers,
            PurchaseOrderService purchaseOrders,
            Clock clock) {
        this.tenants = tenants;
        this.brands = brands;
        this.categories = categories;
        this.products = products;
        this.warehouses = warehouses;
        this.stock = stock;
        this.suppliers = suppliers;
        this.purchaseOrders = purchaseOrders;
        this.clock = clock;
    }

    /** Un articolo del pacchetto: prezzi in euro, giacenze per magazzino centrale e negozio. */
    private record Item(
            String code,
            String category,
            String brand,
            String title,
            String description,
            String price,
            String cost,
            String supplier,
            int centralQty,
            int storeQty,
            int threshold) {}

    private static final String HAIR = "Cura dei capelli";
    private static final String TOOLS = "Strumenti professionali";
    private static final String ACCESSORIES = "Accessori";

    private static final String BELLEZZA = MAIN_SUPPLIER;
    private static final String NATURA = "Natura Cosmetici Srl";
    private static final String TECNO = "TecnoHair Italia";
    private static final String PACK = "Packaging Veneto";

    private static final List<Item> ITEMS = List.of(
            new Item(
                    "SHAMPOO-NUTRI-250",
                    HAIR,
                    "Seta Viva",
                    "Shampoo nutriente 250 ml",
                    "Per capelli secchi e trattati, all'olio di argan.",
                    "14.90",
                    "5.20",
                    BELLEZZA,
                    24,
                    8,
                    6),
            new Item(
                    "SHAMPOO-ANTIFORF-250",
                    HAIR,
                    "Seta Viva",
                    "Shampoo antiforfora 250 ml",
                    "Uso frequente, con piroctone olamina.",
                    "13.50",
                    "4.80",
                    BELLEZZA,
                    4,
                    1,
                    6),
            new Item(
                    "BALSAMO-IDRA-200",
                    HAIR,
                    "Seta Viva",
                    "Balsamo idratante 200 ml",
                    "Districa e ammorbidisce senza appesantire.",
                    "12.90",
                    "4.40",
                    BELLEZZA,
                    18,
                    6,
                    5),
            new Item(
                    "MASCHERA-RIC-500",
                    HAIR,
                    "Seta Viva",
                    "Maschera ricostruttrice 500 ml",
                    "Trattamento intensivo alla cheratina.",
                    "24.90",
                    "9.10",
                    BELLEZZA,
                    10,
                    3,
                    4),
            new Item(
                    "OLIO-ARGAN-100",
                    HAIR,
                    "Erbe di Sole",
                    "Olio di argan bio 100 ml",
                    "Puro al 100%, certificato biologico.",
                    "19.90",
                    "7.30",
                    NATURA,
                    15,
                    5,
                    4),
            new Item(
                    "SIERO-PUNTE-50",
                    HAIR,
                    "Erbe di Sole",
                    "Siero punte secche 50 ml",
                    "Sigilla le doppie punte, effetto lucido.",
                    "16.50",
                    "5.90",
                    NATURA,
                    2,
                    0,
                    5),
            new Item(
                    "LACCA-FORTE-300",
                    HAIR,
                    "Erbe di Sole",
                    "Lacca tenuta forte 300 ml",
                    "Senza residui, si elimina con la spazzola.",
                    "11.90",
                    "3.90",
                    NATURA,
                    30,
                    10,
                    8),
            new Item(
                    "CERA-OPACA-100",
                    HAIR,
                    "Erbe di Sole",
                    "Cera modellante opaca 100 ml",
                    "Tenuta media, effetto naturale.",
                    "13.90",
                    "4.60",
                    NATURA,
                    12,
                    4,
                    4),
            new Item(
                    "PHON-PRO-2200",
                    TOOLS,
                    "TecnoHair",
                    "Asciugacapelli professionale 2200 W",
                    "Motore AC, 6 velocita', funzione ionica.",
                    "89.00",
                    "41.00",
                    TECNO,
                    6,
                    2,
                    2),
            new Item(
                    "PIASTRA-CERAMICA",
                    TOOLS,
                    "TecnoHair",
                    "Piastra in ceramica e tormalina",
                    "Temperatura regolabile da 140 a 230 gradi.",
                    "69.00",
                    "29.50",
                    TECNO,
                    5,
                    1,
                    2),
            new Item(
                    "ARRICCIACAPELLI-25",
                    TOOLS,
                    "TecnoHair",
                    "Ferro arricciacapelli 25 mm",
                    "Rivestimento in titanio, spegnimento automatico.",
                    "49.00",
                    "21.00",
                    TECNO,
                    1,
                    0,
                    2),
            new Item(
                    "SPAZZOLA-TERMICA-43",
                    TOOLS,
                    "TecnoHair",
                    "Spazzola termica 43 mm",
                    "Cilindro in ceramica per la piega.",
                    "18.90",
                    "6.80",
                    TECNO,
                    14,
                    4,
                    4),
            new Item(
                    "FORBICI-TAGLIO-6",
                    TOOLS,
                    "TecnoHair",
                    "Forbici da taglio 6 pollici",
                    "Acciaio giapponese, con astuccio.",
                    "59.00",
                    "24.00",
                    TECNO,
                    4,
                    1,
                    2),
            new Item(
                    "PETTINE-CARBONIO",
                    ACCESSORIES,
                    "Orbita Wear",
                    "Pettine in carbonio",
                    "Antistatico, resiste al calore.",
                    "6.90",
                    "1.80",
                    BELLEZZA,
                    40,
                    15,
                    10),
            new Item(
                    "MANTELLINA-TAGLIO",
                    ACCESSORIES,
                    "Orbita Wear",
                    "Mantellina da taglio",
                    "Impermeabile, chiusura a bottone.",
                    "15.90",
                    "5.50",
                    PACK,
                    9,
                    3,
                    3),
            new Item(
                    "BEAUTY-CASE",
                    ACCESSORIES,
                    "Orbita Wear",
                    "Beauty case da viaggio",
                    "Con flaconi da 100 ml riutilizzabili.",
                    "22.00",
                    "8.40",
                    PACK,
                    3,
                    0,
                    4));

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DemoShopDataLoader.DEMO_SHOP))
                .map(TenantResponse::id)
                .findFirst()
                .ifPresent(shopId -> TenantContext.runAs(shopId, this::populateIfMissing));
    }

    private void populateIfMissing() {
        boolean present = suppliers.list().stream().anyMatch(s -> s.name().equals(MAIN_SUPPLIER));
        List<WarehouseResponse> byPriority = warehouses.list().stream()
                .sorted(Comparator.comparingInt(WarehouseResponse::priority))
                .toList();
        if (present || byPriority.size() < 2) {
            return;
        }
        UUID central = byPriority.get(0).id();
        UUID store = byPriority.get(1).id();

        Map<String, UUID> supplierIds = createSuppliers();

        Map<String, UUID> brandIds = new HashMap<String, UUID>();
        brands.list().forEach(brand -> brandIds.put(brand.name(), brand.id()));
        Map<String, UUID> categoryIds = ensureCategories();

        Map<String, List<PurchaseOrderLineRequest>> orderLines = new HashMap<String, List<PurchaseOrderLineRequest>>();
        for (Item item : ITEMS) {
            UUID brand = brandIds.computeIfAbsent(
                    item.brand(), name -> brands.create(new BrandRequest(name)).id());
            var product = products.create(new ProductRequest(
                    item.code(),
                    ProductType.PHYSICAL,
                    brand,
                    new BigDecimal("22"),
                    null,
                    Set.of(categoryIds.get(item.category())),
                    List.of(new TranslationDto("it", item.title(), item.description())),
                    new BigDecimal(item.price()),
                    null));
            products.changeStatus(product.id(), new ProductStatusRequest(ProductStatus.PUBLISHED));
            UUID variant = product.variants().getFirst().id();
            receive(central, variant, item.centralQty(), item.cost());
            receive(store, variant, item.storeQty(), item.cost());
            stock.updateThreshold(variant, new ThresholdRequest(item.threshold()));
            UUID supplier = supplierIds.get(item.supplier());
            suppliers.saveItem(new SupplierItemRequest(
                    supplier,
                    variant,
                    supplierCode(item),
                    new BigDecimal(item.cost()),
                    item.supplier().equals(TECNO) ? 7 : 3,
                    true));
            if (item.centralQty() + item.storeQty() < item.threshold()) {
                orderLines
                        .computeIfAbsent(item.supplier(), key -> new ArrayList<>())
                        .add(new PurchaseOrderLineRequest(variant, item.threshold() * 3, new BigDecimal(item.cost())));
            }
        }

        createOrders(supplierIds, central, orderLines);
        log.info("Pacchetto demo: {} articoli e 4 fornitori aggiunti al negozio demo", ITEMS.size());
    }

    private Map<String, UUID> createSuppliers() {
        Map<String, UUID> supplierIds = new HashMap<String, UUID>();
        supplierIds.put(
                BELLEZZA,
                supplier(
                        BELLEZZA,
                        "ordini@bellezzapro.example",
                        "+39 02 4455667",
                        "IT02345678901",
                        "Consegna in 48 ore, minimo d'ordine 150 euro."));
        supplierIds.put(
                NATURA,
                supplier(
                        NATURA,
                        "vendite@naturacosmetici.example",
                        "+39 055 778899",
                        "IT03456789012",
                        "Linea bio certificata."));
        supplierIds.put(
                TECNO,
                supplier(
                        TECNO,
                        "b2b@tecnohair.example",
                        "+39 011 3344556",
                        "IT04567890123",
                        "Garanzia 2 anni sugli elettrici."));
        supplierIds.put(PACK, supplier(PACK, "info@packagingveneto.example", null, "IT05678901234", null));
        return supplierIds;
    }

    private Map<String, UUID> ensureCategories() {
        Map<String, UUID> categoryIds = new HashMap<String, UUID>();
        categories.list().forEach(category -> categoryIds.put(category.name(), category.id()));
        int nextCategoryOrder = categoryIds.size() + 1;
        for (String name : List.of(HAIR, TOOLS, ACCESSORIES)) {
            if (!categoryIds.containsKey(name)) {
                categoryIds.put(
                        name,
                        categories
                                .create(new ProductCategoryRequest(name, null, nextCategoryOrder++))
                                .id());
            }
        }
        return categoryIds;
    }

    private void createOrders(
            Map<String, UUID> supplierIds, UUID central, Map<String, List<PurchaseOrderLineRequest>> orderLines) {
        // Un ordine gia' inviato e uno in bozza, cosi' la pagina degli ordini ai fornitori non e' vuota.
        var sent = orderLines.get(BELLEZZA);
        if (sent != null) {
            var order = purchaseOrders.create(new PurchaseOrderRequest(
                    supplierIds.get(BELLEZZA),
                    central,
                    LocalDate.now(clock).plusDays(2),
                    "Riordino settimanale",
                    sent));
            purchaseOrders.send(order.id());
        }
        var draft = orderLines.get(TECNO);
        if (draft != null) {
            purchaseOrders.create(new PurchaseOrderRequest(
                    supplierIds.get(TECNO), central, null, "Da confermare con il rappresentante", draft));
        }
    }

    private UUID supplier(String name, String email, @Nullable String phone, String vat, @Nullable String notes) {
        return suppliers
                .create(new SupplierRequest(name, email, phone, vat, notes, true))
                .id();
    }

    private static String supplierCode(Item item) {
        String prefix = item.supplier().substring(0, 2).toUpperCase(Locale.ROOT);
        return prefix + "-" + item.code();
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
}
