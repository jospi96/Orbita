package it.orbita.ecommerce.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dto.OrderSerialResponse;
import it.orbita.ecommerce.dto.PickingListResponse;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.inventory.dto.ReservationAllocation;
import it.orbita.inventory.dto.SerialResponse;
import it.orbita.inventory.model.SerialStatus;
import it.orbita.inventory.service.ReservationService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;

/** Da dove si preleva la merce degli ordini e con quali numeri di serie. */
@Service
class OrderPickingServiceImpl {

    private final ReservationService reservations;
    private final StockService stock;
    private final WarehouseService warehouses;

    OrderPickingServiceImpl(ReservationService reservations, StockService stock, WarehouseService warehouses) {
        this.reservations = reservations;
        this.stock = stock;
        this.warehouses = warehouses;
    }

    PickingListResponse list(List<ShopOrder> orders) {
        Map<UUID, String> names = new LinkedHashMap<>();
        warehouses.list().forEach(warehouse -> names.put(warehouse.id(), warehouse.name()));
        Map<UUID, List<PickingListResponse.PickingLine>> byWarehouse = new HashMap<>();
        for (ShopOrder order : orders) {
            if (order.getReservationId() != null) {
                collect(order, byWarehouse);
            }
        }
        List<PickingListResponse.PickingWarehouse> result = new ArrayList<>();
        names.forEach((id, name) -> {
            if (byWarehouse.containsKey(id)) {
                result.add(new PickingListResponse.PickingWarehouse(name, byWarehouse.get(id)));
            }
        });
        return new PickingListResponse(
                orders.stream().map(ShopOrder::getNumber).toList(),
                result,
                orders.stream()
                        .flatMap(order -> order.getLines().stream()
                                .filter(line -> line.getVariantId() == null)
                                .map(line -> toLine(order, line, line.getQuantity(), List.of())))
                        .toList());
    }

    private static Map<UUID, OrderLine> stockLines(ShopOrder order) {
        return ShopSupportServiceImpl.indexBy(
                order.getLines().stream()
                        .filter(line -> line.getVariantId() != null)
                        .toList(),
                OrderLine::getVariantId);
    }

    private static PickingListResponse.PickingLine toLine(
            ShopOrder order, OrderLine line, int quantity, List<String> serials) {
        return new PickingListResponse.PickingLine(
                order.getNumber(),
                line.getProductCode(),
                line.getVariantCode(),
                line.getTitle(),
                line.getLabel(),
                quantity,
                serials);
    }

    /** I prodotti senza giacenza (virtuali o illimitati) non hanno un magazzino e non si prelevano. */
    private void collect(ShopOrder order, Map<UUID, List<PickingListResponse.PickingLine>> byWarehouse) {
        Map<UUID, OrderLine> lines = stockLines(order);
        Map<UUID, List<SerialResponse>> serials = stock.soldSerials(order.getNumber());
        for (ReservationAllocation allocation :
                reservations.get(order.getReservationId()).allocations()) {
            OrderLine line = lines.get(allocation.variantId());
            if (allocation.warehouseId() == null || line == null) {
                continue;
            }
            byWarehouse
                    .computeIfAbsent(allocation.warehouseId(), id -> new ArrayList<>())
                    .add(toLine(
                            order,
                            line,
                            allocation.quantity(),
                            serials.getOrDefault(allocation.variantId(), List.of()).stream()
                                    .filter(serial -> allocation.warehouseId().equals(serial.warehouseId()))
                                    .map(SerialResponse::serial)
                                    .toList()));
        }
    }

    /** Pezzi con numero di serie usciti con l'ordine; {@code withAlternatives} aggiunge quelli con cui scambiarli. */
    List<OrderSerialResponse> serials(ShopOrder order, boolean withAlternatives) {
        Map<UUID, OrderLine> lines = stockLines(order);
        List<OrderSerialResponse> result = new ArrayList<>();
        stock.soldSerials(order.getNumber()).forEach((variantId, sold) -> {
            List<SerialResponse> available = withAlternatives
                    ? stock.serials(variantId).stream()
                            .filter(serial -> serial.status() == SerialStatus.IN_STOCK)
                            .toList()
                    : List.of();
            OrderLine line = lines.get(variantId);
            for (SerialResponse serial : sold) {
                result.add(new OrderSerialResponse(
                        variantId,
                        line == null ? "" : line.getTitle(),
                        serial.serial(),
                        serial.warehouseName(),
                        available.stream()
                                .filter(other -> other.warehouseId().equals(serial.warehouseId()))
                                .map(SerialResponse::serial)
                                .toList()));
            }
        });
        return result;
    }
}
