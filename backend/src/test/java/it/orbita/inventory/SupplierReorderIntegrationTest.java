package it.orbita.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import it.orbita.inventory.dto.ExportFile;
import it.orbita.inventory.dto.FromReorderRequest;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.OrderFormatColumnDto;
import it.orbita.inventory.dto.OrderFormatRequest;
import it.orbita.inventory.dto.PurchaseOrderLineRequest;
import it.orbita.inventory.dto.PurchaseOrderRequest;
import it.orbita.inventory.dto.PurchaseOrderResponse;
import it.orbita.inventory.dto.ReceiptLineRequest;
import it.orbita.inventory.dto.ReceiptRequest;
import it.orbita.inventory.dto.ReorderRow;
import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.StockPolicyRequest;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.model.OrderExportField;
import it.orbita.inventory.model.PurchaseOrderStatus;
import it.orbita.inventory.model.SerialStatus;
import it.orbita.inventory.service.PurchaseOrderService;
import it.orbita.inventory.service.ReorderService;
import it.orbita.inventory.service.ReservationService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.SupplierService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.ProductService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fornitori, riordino, ordini ai fornitori con carico, lotti e numeri di serie. */
@SpringBootTest
@ActiveProfiles("test")
class SupplierReorderIntegrationTest {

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
    SupplierService suppliers;

    @Autowired
    ReorderService reorder;

    @Autowired
    PurchaseOrderService orders;

    private UUID shop;
    private UUID warehouse;

    @BeforeEach
    void createShop() {
        shop = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(), Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                .id();
        warehouse = as(() -> warehouses
                .create(new WarehouseRequest("Centrale", null, true, 1, true))
                .id());
    }

    @Test
    void reorderSuggestsWhatTheSalesNeedAndTheOrderLoadsTheGoods() {
        as(() -> {
            UUID mug = variantOf(products.create(product("TAZZA", ProductType.PHYSICAL)));
            receive(mug, 10, null, null, List.of());
            sell(mug, 9);
            UUID supplier = suppliers
                    .create(new SupplierRequest("Ceramiche Rossi", "ordini@rossi.it", null, null, null, true))
                    .id();
            suppliers.saveItem(new SupplierItemRequest(supplier, mug, "R-100", new BigDecimal("5"), 10, true));

            // 9 vendute in 30 giorni: per 10 giorni di consegna + 7 di scorta ne servono 6, ce n'e' 1.
            ReorderRow row = reorder.report().rows().getFirst();
            assertThat(row.suggested()).isEqualTo(5);
            assertThat(row.coverageDays()).isEqualTo(3);
            assertThat(row.supplierName()).isEqualTo("Ceramiche Rossi");
            assertThat(reorder.csv(supplier)).contains("R-100;TAZZA;TAZZA;5;5,00");

            PurchaseOrderResponse order = orders.fromReorder(new FromReorderRequest(supplier, warehouse));
            assertThat(order.number()).isEqualTo("OF-00001");
            assertThat(order.total()).isEqualByComparingTo("25.00");
            orders.send(order.id());
            assertThat(reorder.report().rows()).isEmpty();

            UUID line = order.lines().getFirst().id();
            PurchaseOrderResponse partial = orders.receive(
                    order.id(), new ReceiptRequest(List.of(new ReceiptLineRequest(line, 2, null, null, null))));
            assertThat(partial.status()).isEqualTo(PurchaseOrderStatus.PARTIAL);
            assertThatThrownBy(() -> orders.receive(
                            order.id(), new ReceiptRequest(List.of(new ReceiptLineRequest(line, 4, null, null, null)))))
                    .isInstanceOf(BusinessRuleException.class);
            PurchaseOrderResponse done = orders.receive(
                    order.id(), new ReceiptRequest(List.of(new ReceiptLineRequest(line, 3, null, null, null))));
            assertThat(done.status()).isEqualTo(PurchaseOrderStatus.RECEIVED);
            assertThat(stock.availability(List.of(mug)).getFirst().available()).isEqualTo(6);
            return null;
        });
    }

    @Test
    void draftOrdersCanBeEditedAndExportedInTheSupplierFormat() {
        as(() -> {
            UUID mug = variantOf(products.create(product("TAZZA", ProductType.PHYSICAL)));
            UUID plate = variantOf(products.create(product("PIATTO", ProductType.PHYSICAL)));
            UUID supplier = suppliers
                    .create(new SupplierRequest("Ceramiche Rossi", null, null, null, null, true))
                    .id();
            suppliers.saveItem(new SupplierItemRequest(supplier, mug, "R-100", new BigDecimal("5"), 10, true));

            assertThat(suppliers.orderFormat(supplier).custom()).isFalse();
            PurchaseOrderResponse order = orders.create(new PurchaseOrderRequest(
                    supplier, warehouse, null, null, List.of(new PurchaseOrderLineRequest(mug, 3, null))));
            assertThat(orders.exportCsv(order.id()).content())
                    .startsWith("\uFEFFcodice_fornitore;codice_articolo;descrizione;quantita;prezzo_unitario\r\n")
                    .contains("R-100;TAZZA;TAZZA;3;5,00");

            PurchaseOrderResponse edited = orders.update(
                    order.id(),
                    new PurchaseOrderRequest(
                            supplier,
                            warehouse,
                            LocalDate.of(2027, 1, 15),
                            "Consegna al mattino",
                            List.of(
                                    new PurchaseOrderLineRequest(mug, 4, null),
                                    new PurchaseOrderLineRequest(plate, 2, new BigDecimal("2.5")))));
            assertThat(edited.lines()).hasSize(2);

            suppliers.saveOrderFormat(
                    supplier,
                    new OrderFormatRequest(
                            ",",
                            false,
                            true,
                            List.of(
                                    new OrderFormatColumnDto(OrderExportField.ORDER_NUMBER, "Ordine"),
                                    new OrderFormatColumnDto(OrderExportField.VARIANT_CODE, "SKU"),
                                    new OrderFormatColumnDto(OrderExportField.QUANTITY, "Qty"),
                                    new OrderFormatColumnDto(OrderExportField.LINE_TOTAL, "Totale"),
                                    new OrderFormatColumnDto(OrderExportField.EXPECTED_ON, "Consegna"))));
            ExportFile file = orders.exportCsv(order.id());
            assertThat(file.fileName()).isEqualTo("ordine-" + order.number() + ".csv");
            assertThat(file.content())
                    .isEqualTo("\uFEFFOrdine,SKU,Qty,Totale,Consegna\r\n"
                            + order.number() + ",TAZZA,4,20.00,2027-01-15\r\n"
                            + order.number() + ",PIATTO,2,5.00,2027-01-15\r\n");
            assertThatThrownBy(() -> suppliers.saveOrderFormat(
                            supplier,
                            new OrderFormatRequest(
                                    ";",
                                    true,
                                    true,
                                    List.of(
                                            new OrderFormatColumnDto(OrderExportField.QUANTITY, "a"),
                                            new OrderFormatColumnDto(OrderExportField.QUANTITY, "b")))))
                    .isInstanceOf(BusinessRuleException.class);

            orders.send(order.id());
            assertThatThrownBy(() -> orders.update(
                            order.id(),
                            new PurchaseOrderRequest(
                                    supplier,
                                    warehouse,
                                    null,
                                    null,
                                    List.of(new PurchaseOrderLineRequest(mug, 1, null)))))
                    .isInstanceOf(InvalidStateException.class);
            return null;
        });
    }

    @Test
    void lotsAreSoldFirstExpiredFirst() {
        as(() -> {
            ProductResponse milk = products.create(product("LATTE", ProductType.PHYSICAL));
            UUID variant = variantOf(milk);
            stock.updatePolicy(milk.id(), new StockPolicyRequest(true, false, false, true, false));
            assertThatThrownBy(() -> receive(variant, 5, null, null, List.of()))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("lotto");
            LocalDate today = LocalDate.now();
            receive(variant, 5, "L1", today.plusDays(50), List.of());
            receive(variant, 5, "L2", today.plusDays(20), List.of());

            sell(variant, 6);

            assertThat(stock.lots(variant, null)).singleElement().satisfies(lot -> {
                assertThat(lot.lotCode()).isEqualTo("L1");
                assertThat(lot.quantity()).isEqualTo(4);
            });
            assertThat(stock.lots(null, 30)).isEmpty();
            assertThat(stock.lots(null, 60)).hasSize(1);
            return null;
        });
    }

    @Test
    void serialNumbersAreRegisteredOnReceiptAndSoldOldestFirst() {
        as(() -> {
            ProductResponse phone = products.create(product("TELEFONO", ProductType.PHYSICAL));
            UUID variant = variantOf(phone);
            stock.updatePolicy(phone.id(), new StockPolicyRequest(true, false, false, false, true));
            assertThatThrownBy(() -> receive(variant, 2, null, null, List.of("SN1")))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("2 numeri di serie");
            receive(variant, 2, null, null, List.of("SN1", "SN2"));
            assertThatThrownBy(() -> receive(variant, 1, null, null, List.of("SN2")))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("SN2");

            sell(variant, 1);

            assertThat(stock.serials(variant))
                    .extracting(s -> s.serial() + ":" + s.status())
                    .containsExactly("SN1:" + SerialStatus.SOLD, "SN2:" + SerialStatus.IN_STOCK);
            return null;
        });
    }

    // --- supporto -----------------------------------------------------------------------------

    private <T> T as(Supplier<T> action) {
        return TenantContext.callAs(shop, action);
    }

    private void receive(UUID variant, int quantity, String lot, LocalDate expiresOn, List<String> serials) {
        stock.record(new MovementRequest(
                MovementType.RECEIPT,
                warehouse,
                variant,
                quantity,
                new BigDecimal("4"),
                null,
                lot,
                expiresOn,
                serials));
    }

    private void sell(UUID variant, int quantity) {
        var reservation = reservations.reserve(new ReservationRequest(
                "cart-" + UUID.randomUUID(), List.of(new ReservationLineRequest(variant, quantity))));
        reservations.confirm(reservation.id(), "ORD-" + quantity);
    }

    private static UUID variantOf(ProductResponse product) {
        return product.variants().getFirst().id();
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
                new BigDecimal("9.90"),
                null);
    }
}
