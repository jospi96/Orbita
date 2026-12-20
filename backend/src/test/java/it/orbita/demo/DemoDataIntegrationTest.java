package it.orbita.demo;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import it.orbita.inventory.service.ReorderService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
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
        });
    }
}
