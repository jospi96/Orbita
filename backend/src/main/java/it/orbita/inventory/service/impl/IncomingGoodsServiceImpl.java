package it.orbita.inventory.service.impl;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import it.orbita.inventory.dao.PurchaseOrderLineRepository;
import it.orbita.inventory.dao.PurchaseOrderRepository;
import it.orbita.inventory.entity.PurchaseOrder;
import it.orbita.inventory.entity.PurchaseOrderLine;
import it.orbita.inventory.model.PurchaseOrderStatus;

/** Merce ordinata ai fornitori e non ancora arrivata. */
@Service
class IncomingGoodsServiceImpl {

    private final PurchaseOrderRepository orders;
    private final PurchaseOrderLineRepository orderLines;

    IncomingGoodsServiceImpl(PurchaseOrderRepository orders, PurchaseOrderLineRepository orderLines) {
        this.orders = orders;
        this.orderLines = orderLines;
    }

    /** Pezzi in arrivo per variante. */
    Map<UUID, Integer> incoming() {
        List<UUID> open = orders
                .findByStatusInOrderByCreatedAtDesc(List.of(PurchaseOrderStatus.SENT, PurchaseOrderStatus.PARTIAL))
                .stream()
                .map(PurchaseOrder::getId)
                .toList();
        if (open.isEmpty()) {
            return Map.of();
        }
        return orderLines.findByOrderIdIn(open).stream()
                .collect(Collectors.groupingBy(
                        PurchaseOrderLine::getVariantId, Collectors.summingInt(PurchaseOrderLine::getMissing)));
    }
}
