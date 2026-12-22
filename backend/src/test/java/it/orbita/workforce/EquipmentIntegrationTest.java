package it.orbita.workforce;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.StockPolicyRequest;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.SupplierService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.ProductService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.dto.EquipmentCatalogRequest;
import it.orbita.workforce.dto.EquipmentDecisionRequest;
import it.orbita.workforce.dto.EquipmentSettingsDto;
import it.orbita.workforce.dto.GiveBackRequest;
import it.orbita.workforce.dto.HandoverRequest;
import it.orbita.workforce.dto.NewEquipmentRequest;
import it.orbita.workforce.dto.SoftwareLicenseRequest;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.model.EquipmentUrgency;
import it.orbita.workforce.model.ReturnOutcome;
import it.orbita.workforce.service.EmployeeService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dalla richiesta di hardware o licenze alla consegna e alla restituzione, con il magazzino vero. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EquipmentIntegrationTest {

    private static final String API = "/api/v1/workforce";
    private static final String MINE = API + "/my-equipment";
    private static final String TEAM = API + "/team-equipment-requests";
    private static final String DESK = API + "/equipment";
    private static final String STOCK = "/api/v1/inventory";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    UserService users;

    @Autowired
    EmployeeService employees;

    @Autowired
    ProductService products;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    SupplierService suppliers;

    @Autowired
    JdbcTemplate jdbc;

    private UUID company;
    private Person lea;
    private Person ada;
    private Person bea;
    private RequestPostProcessor admin;
    private RequestPostProcessor keeper;
    private UUID warehouse;
    private UUID laptop;
    private UUID mouse;

    private record Person(UUID id, RequestPostProcessor token) {}

    /** Un portatile da 900 euro con numero di serie, due pezzi; un mouse da 20 euro che non c'e'. */
    @BeforeEach
    void createCompany() throws Exception {
        company = tenants.create(new CreateTenantRequest("Dotazioni " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
        admin = TestTokens.staffOf(company, names(SystemRole.ADMIN));
        keeper = TestTokens.staffOf(company, names(SystemRole.WAREHOUSE_KEEPER));
        TenantContext.runAs(company, () -> {
            account("capo", SystemRole.ADMIN);
            lea = person("Lea", SystemRole.PROJECT_LEAD, null);
            ada = person("Ada", SystemRole.CONSULTANT, lea.id());
            bea = person("Bea", SystemRole.CONSULTANT, lea.id());
            warehouse = warehouses
                    .create(new WarehouseRequest("Ufficio", null, false, 1, true))
                    .id();
            ProductResponse laptops = product("NOTE-14", "Portatile 14 pollici", "1200");
            stock.updatePolicy(laptops.id(), new StockPolicyRequest(true, false, false, false, true));
            laptop = laptops.variants().getFirst().id();
            mouse = product("MOUSE", "Mouse", "30").variants().getFirst().id();
            receive(laptop, "900", "SN-1", "SN-2");
            UUID supplier = suppliers
                    .create(new SupplierRequest("Fornitore", "ordini@example.com", null, null, null, true))
                    .id();
            suppliers.saveItem(new SupplierItemRequest(supplier, mouse, "M-1", new BigDecimal("20"), 3, true));
        });
        call(put(DESK + "/catalog"), keeper, new EquipmentCatalogRequest(List.of(laptop, mouse)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void anExpensivePieceNeedsTheAdministratorTooAndEndsUpWithItsSerialNumber() throws Exception {
        UUID request = ask(ada, laptop);
        call(get(MINE), ada.token(), null)
                .andExpect(jsonPath("$.requests[0].status").value("PENDING"))
                .andExpect(jsonPath("$.requests[0].estimatedCost").doesNotExist());

        decide(request, lea.token())
                .andExpect(jsonPath("$.status").value("ESCALATED"))
                .andExpect(jsonPath("$.estimatedCost").value(900))
                .andExpect(jsonPath("$.decidable").value(false));
        assertThat(mails(ada.id())).contains("capo@" + company + ".example");
        call(post(TEAM + "/{id}/decision", request), lea.token(), yes()).andExpect(status().isConflict());
        decide(request, admin).andExpect(jsonPath("$.status").value("APPROVED"));
        assertThat(free(laptop)).isEqualTo(1);

        JsonNode desk = read(call(get(DESK), keeper, null));
        assertThat(desk.at("/toDeliver/0/ready").asBoolean()).isTrue();
        call(post(DESK + "/assignments"), keeper, forRequest(request, laptop, null))
                .andExpect(status().isUnprocessableContent());
        JsonNode given = read(call(post(DESK + "/assignments"), keeper, forRequest(request, laptop, serial("SN-2")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serial").value("SN-2")));

        assertThat(free(laptop)).isEqualTo(1);
        assertThat(serialStatus("SN-1")).isEqualTo("IN_STOCK");
        assertThat(serialStatus("SN-2")).isEqualTo("ASSIGNED");
        call(get(STOCK + "/movements?variantId=" + laptop), keeper, null)
                .andExpect(jsonPath("$.items[0].type").value("ASSIGNMENT"))
                .andExpect(jsonPath("$.items[0].note").value("A Ada Prova"));

        call(post(MINE + "/{id}/confirm", id(given)), bea.token(), null).andExpect(status().isNotFound());
        call(post(MINE + "/{id}/confirm", id(given)), ada.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedOn").isNotEmpty());

        giveBack(id(given), ReturnOutcome.RETURNED).andExpect(status().isOk());
        assertThat(serialStatus("SN-2")).isEqualTo("IN_STOCK");
        assertThat(free(laptop)).isEqualTo(2);
        giveBack(id(given), ReturnOutcome.LOST).andExpect(status().isConflict());
        call(get(MINE), ada.token(), null)
                .andExpect(jsonPath("$.equipment", hasSize(0)))
                .andExpect(jsonPath("$.requests[0].status").value("DELIVERED"));
    }

    @Test
    void aMissingPieceIsOrderedAndSetAsideWhenItArrives() throws Exception {
        UUID first = ask(ada, mouse);
        UUID second = ask(bea, mouse);
        decide(first, lea.token()).andExpect(jsonPath("$.status").value("APPROVED"));
        decide(second, lea.token()).andExpect(jsonPath("$.supplyNote", startsWith("Ordine ")));
        call(get(STOCK + "/purchase-orders"), keeper, null)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status").value("DRAFT"))
                .andExpect(jsonPath("$[0].total").value(20));
        call(post(DESK + "/assignments"), keeper, forRequest(first, mouse, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVENTORY_INSUFFICIENT_STOCK"));

        TenantContext.runAs(company, () -> receive(mouse, "20"));

        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(ready(first)).isTrue());
        assertThat(ready(second)).isFalse();
        call(post(DESK + "/assignments"), keeper, forRequest(second, mouse, null))
                .andExpect(status().isConflict());
        call(post(MINE + "/requests/{id}/withdraw", first), ada.token(), null)
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(ready(second)).isTrue());
    }

    @Test
    void aFreeRequestNeedsItsCostAndCanBeSatisfiedWithAnything() throws Exception {
        UUID request = id(read(call(
                        post(MINE + "/requests"),
                        ada.token(),
                        new NewEquipmentRequest(
                                null, null, "Sedia ergonomica", "Mal di schiena", EquipmentUrgency.HIGH, null))
                .andExpect(status().isCreated())));
        call(post(TEAM + "/{id}/decision", request), lea.token(), yes())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("WORKFORCE_EQUIPMENT_COST_REQUIRED"));
        call(
                        post(TEAM + "/{id}/decision", request),
                        lea.token(),
                        new EquipmentDecisionRequest(true, null, new BigDecimal("250")))
                .andExpect(jsonPath("$.status").value("APPROVED"));
        assertThat(toOrder()).containsExactly("Sedia ergonomica");

        call(
                        post(DESK + "/assignments"),
                        keeper,
                        new HandoverRequest(request, null, null, null, null, "Sedia ergonomica", "S-77", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("OTHER"))
                .andExpect(jsonPath("$.serial").value("S-77"));
        assertThat(toOrder()).isEmpty();
    }

    @Test
    void licenseSeatsRunOutAndComeBack() throws Exception {
        UUID license = id(read(call(
                        post(DESK + "/licenses"),
                        keeper,
                        license(1, LocalDate.now().plusDays(10)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.renewalDue").value(true))));
        UUID first = askLicense(ada, license);
        UUID second = askLicense(bea, license);
        // Un posto costa 700 euro, ma il secondo via libera riguarda solo l'hardware.
        decide(first, lea.token()).andExpect(jsonPath("$.status").value("APPROVED"));
        decide(second, lea.token()).andExpect(jsonPath("$.status").value("APPROVED"));
        assertThat(toOrder()).containsExactly("Editor, un posto in piu'");
        call(get(DESK + "/licenses"), keeper, null)
                .andExpect(jsonPath("$[0].requested").value(2))
                .andExpect(jsonPath("$[0].free").value(-1));

        UUID seat = id(read(call(post(DESK + "/assignments"), keeper, seat(first, null, license))
                .andExpect(status().isCreated())));
        call(post(DESK + "/assignments"), keeper, seat(second, null, license)).andExpect(status().isConflict());
        call(put(DESK + "/licenses/{id}", license), keeper, license(0, null)).andExpect(status().isConflict());
        giveBack(seat, ReturnOutcome.RETURNED).andExpect(status().isOk());
        call(post(DESK + "/assignments"), keeper, seat(null, ada.id(), license)).andExpect(status().isConflict());
        call(post(DESK + "/assignments"), keeper, seat(second, null, license)).andExpect(status().isCreated());

        call(post(DESK + "/licenses/{id}/renew", license), keeper, null)
                .andExpect(jsonPath("$.renewsOn")
                        .value(LocalDate.now().plusDays(10).plusMonths(12).toString()))
                .andExpect(jsonPath("$.renewalDue").value(false));
    }

    @Test
    void whoLeavesMustGiveBackWhatTheyHave() throws Exception {
        UUID given = id(read(call(
                        post(DESK + "/assignments"),
                        keeper,
                        new HandoverRequest(null, ada.id(), laptop, serial("SN-1"), null, null, null, "Con borsa"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueBack").value(false))));

        TenantContext.runAs(company, () -> employees.update(ada.id(), card("Ada", lea.id(), null, false)));

        call(get(DESK), keeper, null)
                .andExpect(jsonPath("$.equipment[0].dueBack").value(true));
        assertThat(mails(ada.id())).contains("capo@" + company + ".example");
        call(
                        post(DESK + "/assignments"),
                        keeper,
                        new HandoverRequest(null, ada.id(), laptop, serial("SN-2"), null, null, null, null))
                .andExpect(status().isUnprocessableContent());
        giveBack(given, ReturnOutcome.LOST)
                .andExpect(jsonPath("$.dueBack").value(false))
                .andExpect(jsonPath("$.outcome").value("LOST"));
        assertThat(serialStatus("SN-1")).isEqualTo("RETIRED");
        assertThat(free(laptop)).isEqualTo(1);
    }

    @Test
    void everyoneSeesOnlyTheirPart() throws Exception {
        UUID request = ask(ada, laptop);
        call(get(MINE + "/options"), ada.token(), null)
                .andExpect(jsonPath("$[*].name", contains("Mouse", "Portatile 14 pollici")))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[1].available").value(true));
        call(get(DESK), ada.token(), null).andExpect(status().isForbidden());
        call(get(TEAM), ada.token(), null).andExpect(status().isForbidden());
        call(post(MINE + "/requests/{id}/withdraw", request), bea.token(), null).andExpect(status().isNotFound());
        RequestPostProcessor stranger = TestTokens.staffOf(company, "TEAM_APPROVE");
        call(get(TEAM), stranger, null).andExpect(jsonPath("$", hasSize(0)));
        call(post(TEAM + "/{id}/decision", request), stranger, yes()).andExpect(status().isNotFound());

        // Chi consegna non puo' togliere il limite di spesa.
        EquipmentSettingsDto noLimit = new EquipmentSettingsDto(null, 30);
        call(put(DESK + "/settings"), keeper, noLimit).andExpect(status().isForbidden());
        call(put(DESK + "/settings"), admin, noLimit).andExpect(status().isOk());
        decide(request, lea.token()).andExpect(jsonPath("$.status").value("APPROVED"));

        call(
                        post(MINE + "/requests"),
                        ada.token(),
                        new NewEquipmentRequest(laptop, null, "Due cose", "Prova", EquipmentUrgency.LOW, null))
                .andExpect(status().isUnprocessableContent());
    }

    // --- supporto ------------------------------------------------------------------------------

    private UUID ask(Person who, UUID variant) throws Exception {
        return id(read(call(
                        post(MINE + "/requests"),
                        who.token(),
                        new NewEquipmentRequest(variant, null, null, "Nuovo progetto", EquipmentUrgency.NORMAL, null))
                .andExpect(status().isCreated())));
    }

    private UUID askLicense(Person who, UUID license) throws Exception {
        return id(read(call(
                        post(MINE + "/requests"),
                        who.token(),
                        new NewEquipmentRequest(null, license, null, "Nuovo progetto", EquipmentUrgency.NORMAL, null))
                .andExpect(status().isCreated())));
    }

    private ResultActions decide(UUID request, RequestPostProcessor who) throws Exception {
        return call(post(TEAM + "/{id}/decision", request), who, yes()).andExpect(status().isOk());
    }

    private static EquipmentDecisionRequest yes() {
        return new EquipmentDecisionRequest(true, null, null);
    }

    private static HandoverRequest forRequest(UUID request, UUID variant, @Nullable UUID serial) {
        return new HandoverRequest(request, null, variant, serial, null, null, null, null);
    }

    private static HandoverRequest seat(@Nullable UUID request, @Nullable UUID person, UUID license) {
        return new HandoverRequest(request, person, null, null, license, null, null, null);
    }

    private static SoftwareLicenseRequest license(int seats, @Nullable LocalDate renewsOn) {
        return new SoftwareLicenseRequest("Editor", null, seats, new BigDecimal("700"), renewsOn, 12, null, true);
    }

    private ResultActions giveBack(UUID given, ReturnOutcome outcome) throws Exception {
        return call(post(DESK + "/assignments/{id}/return", given), keeper, new GiveBackRequest(outcome, null));
    }

    private boolean ready(UUID request) throws Exception {
        for (JsonNode row : read(call(get(DESK), keeper, null)).at("/toDeliver")) {
            if (row.at("/id").asString().equals(request.toString())) {
                return row.at("/ready").asBoolean();
            }
        }
        return false;
    }

    private int free(UUID variant) throws Exception {
        for (JsonNode row : read(call(get(DESK + "/catalog"), keeper, null))) {
            if (row.at("/variantId").asString().equals(variant.toString())) {
                return row.at("/free").asInt();
            }
        }
        throw new AssertionError("Articolo fuori dal catalogo delle dotazioni");
    }

    private UUID serial(String serial) throws Exception {
        for (JsonNode row : read(call(get(DESK + "/items/{id}/serials", laptop), keeper, null))) {
            if (row.at("/serial").asString().equals(serial)) {
                return id(row);
            }
        }
        throw new AssertionError(serial + " non e' in magazzino");
    }

    private String serialStatus(String serial) {
        return jdbc.queryForObject(
                "select status from inventory_serial where variant_id = ? and serial = ?",
                String.class,
                laptop,
                serial);
    }

    private List<String> toOrder() throws Exception {
        List<String> names = new ArrayList<>();
        read(call(get(STOCK + "/reorder"), keeper, null))
                .at("/specialOrders")
                .forEach(row -> names.add(row.at("/description").asString()));
        return names;
    }

    private List<String> mails(UUID person) {
        return jdbc.queryForList(
                "select recipient_email from notification where reference_id = ?", String.class, person);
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

    private void receive(UUID variant, String cost, String... serials) {
        stock.record(new MovementRequest(
                MovementType.RECEIPT,
                warehouse,
                variant,
                Math.max(serials.length, 1),
                new BigDecimal(cost),
                null,
                null,
                null,
                List.of(serials)));
    }

    private UUID account(String name, SystemRole role) {
        return users.addMember(new CreateUserRequest(
                        name.toLowerCase(Locale.ROOT) + "@" + company + ".example",
                        name,
                        "Password-molto-lunga-1",
                        Set.of(role)))
                .userId();
    }

    private Person person(String name, SystemRole role, @Nullable UUID manager) {
        UUID user = account(name, role);
        UUID id = employees.create(card(name, manager, user, true)).id();
        return new Person(id, TestTokens.userOf(company, user, names(role)));
    }

    private static EmployeeRequest card(String name, @Nullable UUID manager, @Nullable UUID user, boolean active) {
        return new EmployeeRequest(
                EmployeeKind.EMPLOYEE, name, "Prova", null, null, null, null, null, null, manager, user, null, active);
    }

    private static String[] names(SystemRole role) {
        return role.permissions().stream().map(Permission::name).toArray(String[]::new);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, RequestPostProcessor who, @Nullable Object body)
            throws Exception {
        request.with(who);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return mvc.perform(request);
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static UUID id(JsonNode node) {
        return UUID.fromString(node.at("/id").asString());
    }
}
