package it.orbita.inventory;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import it.orbita.inventory.dto.Availability;
import it.orbita.inventory.dto.InventorySettingsRequest;
import it.orbita.inventory.dto.LotResponse;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.ReservationAllocation;
import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.inventory.dto.StockPolicyRequest;
import it.orbita.inventory.dto.ThresholdRequest;
import it.orbita.inventory.dto.TransferRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.event.StockLow;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.InventorySettingsService;
import it.orbita.inventory.service.ReservationService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductStatusRequest;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.ProductService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Magazzino con piu' magazzini, prenotazioni a tempo e vendita sotto zero, in un'azienda nuova per test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(InventoryIntegrationTest.MovableClockConfig.class)
class InventoryIntegrationTest {

    /** Orologio che i test possono spostare in avanti per far scadere le prenotazioni. */
    static final class MovableClock extends Clock {

        private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2027-01-11T09:00:00Z"));

        void advance(Duration duration) {
            now.updateAndGet(instant -> instant.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class MovableClockConfig {

        @Bean
        @Primary
        MovableClock movableClock() {
            return new MovableClock();
        }
    }

    @Autowired
    MovableClock clock;

    @Autowired
    TenantService tenants;

    @Autowired
    ProductService products;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    ReservationService reservations;

    @Autowired
    InventorySettingsService settings;

    @Autowired
    MockMvc mvc;

    @Autowired
    ApplicationEvents events;

    private UUID shop;
    private UUID main;
    private UUID second;
    private UUID backroom;
    private UUID tshirt;
    private UUID tshirtProduct;

    @BeforeEach
    void createShopWithStock() {
        shop = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(), Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                .id();
        as(() -> {
            main = warehouses
                    .create(new WarehouseRequest("Centrale", null, true, 1, true))
                    .id();
            second = warehouses
                    .create(new WarehouseRequest("Secondario", null, true, 2, true))
                    .id();
            backroom = warehouses
                    .create(new WarehouseRequest("Retro", null, false, 3, true))
                    .id();
            var product = products.create(product("TSHIRT", ProductType.PHYSICAL));
            tshirtProduct = product.id();
            tshirt = product.variants().getFirst().id();
            receive(main, tshirt, 2, "10");
            receive(second, tshirt, 5, "16");
            receive(backroom, tshirt, 10, null);
            return null;
        });
    }

    @Test
    void onlyOnlineWarehousesCountAndTheAverageCostIsWeighted() {
        as(() -> {
            assertThat(available(tshirt)).isEqualTo(7);
            var row = stock.overview("TSHIRT", 0, 10).items().getFirst();
            assertThat(row.onHand()).isEqualTo(17);
            assertThat(row.availableOnline()).isEqualTo(7);
            // (2 x 10 + 5 x 16) / 7; il carico senza costo non cambia la media.
            assertThat(row.averageCost()).isEqualByComparingTo("14.2857");
            return null;
        });
    }

    @Test
    void theStockRowTellsWhetherTheProductIsPublishedOnline() {
        as(() -> {
            assertThat(stock.overview("TSHIRT", 0, 10).items().getFirst().productStatus())
                    .isEqualTo(ProductStatus.DRAFT);
            products.changeStatus(tshirtProduct, new ProductStatusRequest(ProductStatus.PUBLISHED));
            assertThat(stock.overview("TSHIRT", 0, 10).items().getFirst().productStatus())
                    .isEqualTo(ProductStatus.PUBLISHED);
            return null;
        });
    }

    @Test
    void aReservationTakesFromWarehousesByPriorityAndExpires() {
        as(() -> {
            ReservationResponse first = reserve("cart-1", tshirt, 4);
            assertThat(first.allocations())
                    .containsExactly(
                            new ReservationAllocation(tshirt, main, 2), new ReservationAllocation(tshirt, second, 2));
            assertThat(first.shipments()).isEqualTo(2);
            assertThat(available(tshirt)).isEqualTo(3);
            assertThatThrownBy(() -> reserve("cart-2", tshirt, 4))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("disponibili 3");

            clock.advance(Duration.ofMinutes(16));
            assertThat(available(tshirt)).isEqualTo(7);
            assertThatThrownBy(() -> reservations.confirm(first.id(), "ORD-1"))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("scaduta");
            return null;
        });
    }

    @Test
    void confirmingSellsTheGoodsAndReleasingFreesThem() {
        as(() -> {
            settings.update(new InventorySettingsRequest(30, true, 30, 7));
            ReservationResponse sold = reserve("cart-1", tshirt, 3);
            assertThat(sold.chargeSplitShipments()).isTrue();
            assertThat(reservations.confirm(sold.id(), "ORD-1").status()).isEqualTo(ReservationStatus.CONFIRMED);
            var row = stock.overview("TSHIRT", 0, 10).items().getFirst();
            assertThat(row.onHand()).isEqualTo(14);
            assertThat(row.reserved()).isZero();
            assertThat(available(tshirt)).isEqualTo(4);
            assertThat(stock.movements(tshirt, null, 0, 10).items())
                    .filteredOn(m -> m.type() == MovementType.SALE)
                    .hasSize(2)
                    .allMatch(m -> "ORD-1".equals(m.reference()));

            ReservationResponse abandoned = reserve("cart-2", tshirt, 4);
            assertThat(available(tshirt)).isZero();
            reservations.release(abandoned.id());
            assertThat(available(tshirt)).isEqualTo(4);
            return null;
        });
    }

    @Test
    void backorderAndUntrackedVirtualProductsCanAlwaysBeSold() {
        as(() -> {
            stock.updatePolicy(tshirtProduct, new StockPolicyRequest(true, true, false, false, false));
            ReservationResponse preorder = reserve("cart-1", tshirt, 10);
            assertThat(preorder.allocations())
                    .containsExactly(
                            new ReservationAllocation(tshirt, main, 2),
                            new ReservationAllocation(tshirt, second, 5),
                            new ReservationAllocation(tshirt, main, 3));
            reservations.confirm(preorder.id(), "ORD-2");
            assertThat(available(tshirt)).isEqualTo(-3);

            UUID ebook = products.create(product("EBOOK", ProductType.VIRTUAL))
                    .variants()
                    .getFirst()
                    .id();
            assertThat(available(ebook)).isNull();
            assertThat(reserve("cart-2", ebook, 100).allocations())
                    .containsExactly(new ReservationAllocation(ebook, null, 100));
            return null;
        });
    }

    @Test
    void goingDownToTheThresholdPublishesStockLowOnce() {
        as(() -> {
            stock.updateThreshold(tshirt, new ThresholdRequest(3));
            reserve("cart-1", tshirt, 3);
            reserve("cart-2", tshirt, 2);
            assertThat(events.stream(StockLow.class)).singleElement().satisfies(event -> {
                assertThat(event.available()).isEqualTo(2);
                assertThat(event.threshold()).isEqualTo(3);
            });
            assertThat(stock.summary().lowStock()).isEqualTo(1);
            return null;
        });
    }

    @Test
    void transfersAndAdjustmentsAreRecordedAsMovements() {
        as(() -> {
            stock.transfer(new TransferRequest(backroom, main, tshirt, 4, "Rifornimento"));
            assertThat(available(tshirt)).isEqualTo(11);
            assertThatThrownBy(() -> stock.transfer(new TransferRequest(main, second, tshirt, 50, null)))
                    .isInstanceOf(BusinessRuleException.class);

            clock.advance(Duration.ofSeconds(1));
            stock.record(new MovementRequest(
                    MovementType.ADJUSTMENT, second, tshirt, 1, null, "Inventario", null, null, null));
            assertThat(available(tshirt)).isEqualTo(7);
            assertThat(stock.movements(tshirt, second, 0, 1).items().getFirst().quantity())
                    .isEqualTo(-4);
            return null;
        });
    }

    @Test
    void theStockPageNeedsTheInventoryPermission() throws Exception {
        mvc.perform(get("/api/v1/inventory/stock").with(TestTokens.staffOf(shop, "INVENTORY_MANAGE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].variantCode").value("TSHIRT"))
                .andExpect(jsonPath("$.items[0].availableOnline").value(7));
        mvc.perform(get("/api/v1/inventory/stock").with(TestTokens.staffOf(shop, "PRODUCTS_MANAGE")))
                .andExpect(status().isForbidden());
    }

    // --- supporto -----------------------------------------------------------------------------

    private <T> T as(Supplier<T> action) {
        return TenantContext.callAs(shop, action);
    }

    private void receive(UUID warehouse, UUID variant, int quantity, String cost) {
        stock.record(new MovementRequest(
                MovementType.RECEIPT,
                warehouse,
                variant,
                quantity,
                cost == null ? null : new BigDecimal(cost),
                null,
                null,
                null,
                null));
    }

    private ReservationResponse reserve(String reference, UUID variant, int quantity) {
        return reservations.reserve(
                new ReservationRequest(reference, List.of(new ReservationLineRequest(variant, quantity))));
    }

    private Integer available(UUID variant) {
        List<Availability> result = stock.availability(List.of(variant));
        return result.getFirst().available();
    }

    private static ProductRequest product(String code, ProductType type) {
        return new ProductRequest(
                code,
                type,
                null,
                new BigDecimal("22"),
                null,
                null,
                List.of(new TranslationDto("it", code, null)),
                new BigDecimal("19.90"),
                null);
    }

    @Test
    void expiredLotsAreNotSoldAndLeaveWithAnAdjustment() {
        as(() -> {
            UUID cream = products.create(product("CREMA", ProductType.PHYSICAL)).id();
            UUID variant = products.get(cream).variants().getFirst().id();
            stock.updatePolicy(cream, new StockPolicyRequest(true, false, true, true, false));
            LocalDate today = LocalDate.now(clock);
            receiveLot(variant, "VECCHIO", today.minusDays(1), 3);
            receiveLot(variant, "NUOVO", today.plusYears(1), 5);

            assertThat(available(variant)).isEqualTo(5);
            assertThatThrownBy(() -> reserve("cart-9", variant, 6)).hasMessageContaining("disponibili 5");
            reservations.confirm(reserve("cart-9", variant, 2).id(), "ORD-9");
            assertThat(stock.lots(variant, null))
                    .extracting(LotResponse::lotCode, LotResponse::quantity)
                    .containsExactly(tuple("VECCHIO", 3), tuple("NUOVO", 3));

            stock.record(new MovementRequest(
                    MovementType.ADJUSTMENT, main, variant, 3, null, "Merce scaduta", null, null, null));
            assertThat(stock.lots(variant, null))
                    .extracting(LotResponse::lotCode, LotResponse::quantity)
                    .containsExactly(tuple("NUOVO", 3));
            assertThat(available(variant)).isEqualTo(3);
            return null;
        });
    }

    private void receiveLot(UUID variant, String lot, LocalDate expiresOn, int quantity) {
        stock.record(
                new MovementRequest(MovementType.RECEIPT, main, variant, quantity, null, null, lot, expiresOn, null));
    }
}
