package it.orbita.demo;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.StockPolicyRequest;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.LoanService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.SupplierService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.ProductService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.EquipmentCatalogRequest;
import it.orbita.workforce.dto.ExpenseSettingsDto;
import it.orbita.workforce.dto.HandoverRequest;
import it.orbita.workforce.dto.SoftwareLicenseRequest;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.EquipmentService;
import it.orbita.workforce.service.EquipmentSetupService;
import it.orbita.workforce.service.ExpenseService;

/** Con il profilo "demo" da' alla societa' di consulenza un magazzino, delle licenze e qualche dotazione. */
@Component
@Profile("demo")
@Order(11)
class DemoEquipmentLoader implements ApplicationRunner {

    private final TenantService tenants;
    private final UserService users;
    private final EmployeeService employees;
    private final ProductService products;
    private final WarehouseService warehouses;
    private final StockService stock;
    private final SupplierService suppliers;
    private final LoanService loans;
    private final EquipmentSetupService setup;
    private final EquipmentService equipment;
    private final ExpenseService expenses;
    private final Clock clock;

    DemoEquipmentLoader(
            TenantService tenants,
            UserService users,
            EmployeeService employees,
            ProductService products,
            WarehouseService warehouses,
            StockService stock,
            SupplierService suppliers,
            LoanService loans,
            EquipmentSetupService setup,
            EquipmentService equipment,
            ExpenseService expenses,
            Clock clock) {
        this.tenants = tenants;
        this.users = users;
        this.employees = employees;
        this.products = products;
        this.warehouses = warehouses;
        this.stock = stock;
        this.suppliers = suppliers;
        this.loans = loans;
        this.setup = setup;
        this.equipment = equipment;
        this.expenses = expenses;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DemoConsultingLoader.DEMO_COMPANY))
                .forEach(tenant -> TenantContext.runAs(tenant.id(), this::populateOnce));
    }

    private void populateOnce() {
        ExpenseSettingsDto rules = expenses.settings();
        if (rules.mileageRate() == null) {
            expenses.updateSettings(new ExpenseSettingsDto(
                    new BigDecimal("0.45"),
                    new BigDecimal("30"),
                    new BigDecimal("50"),
                    rules.exemptItaly(),
                    rules.exemptAbroad(),
                    rules.receiptsRequired()));
        }
        if (!setup.licenses().isEmpty() || !warehouses.list().isEmpty()) {
            return;
        }
        users.addMember(new CreateUserRequest(
                "marco@consulenza-demo.it", "Marco Conti", "Demo-staff-2026", Set.of(SystemRole.WAREHOUSE_KEEPER)));
        UUID office = warehouses
                .create(new WarehouseRequest("Ufficio di Milano", "Via Torino 5, Milano", false, 1, true))
                .id();
        UUID supplier = suppliers
                .create(new SupplierRequest("Forniture Ufficio Demo", "ordini@example.com", null, null, null, true))
                .id();
        ProductResponse laptops = product("NB-14", "Portatile 14 pollici", "1190");
        stock.updatePolicy(laptops.id(), new StockPolicyRequest(true, false, false, false, true));
        UUID laptop = variant(laptops, supplier, "940");
        UUID monitor = variant(product("MON-27", "Monitor 27 pollici", "289"), supplier, "215");
        UUID headset = variant(product("CUF-01", "Cuffie con microfono", "79"), supplier, "52");
        receive(office, laptop, 4, "940", List.of("NB14-0001", "NB14-0002", "NB14-0003", "NB14-0004"));
        receive(office, monitor, 3, "215", null);
        setup.updateCatalog(new EquipmentCatalogRequest(List.of(laptop, monitor, headset)));

        LocalDate today = LocalDate.now(clock);
        UUID editor = license("Ambiente di sviluppo", 3, "169", today.plusDays(20));
        license("Suite per l'ufficio", 10, "126", today.plusMonths(7));
        give("Davide Ferri", laptop, loans.freeSerials(laptop).getFirst().id(), null);
        give("Davide Ferri", null, null, editor);
        give("Sofia Galli", laptop, loans.freeSerials(laptop).getFirst().id(), null);
        give("Sofia Galli", monitor, null, null);
    }

    private ProductResponse product(String code, String title, String price) {
        return products.create(new ProductRequest(
                code,
                ProductType.PHYSICAL,
                null,
                new BigDecimal(22),
                null,
                Set.of(),
                List.of(new TranslationDto("it", title, null)),
                new BigDecimal(price),
                null));
    }

    private UUID variant(ProductResponse product, UUID supplier, String cost) {
        UUID variant = product.variants().getFirst().id();
        suppliers.saveItem(
                new SupplierItemRequest(supplier, variant, "F-" + product.code(), new BigDecimal(cost), 5, true));
        return variant;
    }

    private void receive(UUID warehouse, UUID variant, int quantity, String cost, @Nullable List<String> serials) {
        stock.record(new MovementRequest(
                MovementType.RECEIPT,
                warehouse,
                variant,
                quantity,
                new BigDecimal(cost),
                "Carico iniziale demo",
                null,
                null,
                serials));
    }

    private UUID license(String name, int seats, String cost, LocalDate renewsOn) {
        return setup.createLicense(new SoftwareLicenseRequest(
                        name, "Software Demo", seats, new BigDecimal(cost), renewsOn, 12, null, true))
                .id();
    }

    private void give(String person, @Nullable UUID variant, @Nullable UUID serial, @Nullable UUID license) {
        employees.directory().stream()
                .filter(candidate -> candidate.name().equals(person))
                .map(EmployeeSummary::id)
                .findFirst()
                .ifPresent(id ->
                        equipment.handOver(new HandoverRequest(null, id, variant, serial, license, null, null, null)));
    }
}
