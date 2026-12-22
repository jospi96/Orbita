package it.orbita.ecommerce.service.impl;

import org.springframework.stereotype.Service;

import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.inventory.dto.SpecialOrderRequest;
import it.orbita.inventory.service.SpecialOrderService;

/** Passa al magazzino le righe libere da ordinare di un ordine confermato, e le toglie se si annulla. */
@Service
class SpecialOrderRequestServiceImpl {

    private final SpecialOrderService specialOrders;

    SpecialOrderRequestServiceImpl(SpecialOrderService specialOrders) {
        this.specialOrders = specialOrders;
    }

    void request(ShopOrder order) {
        specialOrders.request(
                order.getNumber(),
                order.getLines().stream()
                        .filter(OrderLine::isToOrder)
                        .map(line -> new SpecialOrderRequest(
                                line.getVariantCode(),
                                line.getLabel() == null ? line.getTitle() : line.getTitle() + " - " + line.getLabel(),
                                line.getQuantity(),
                                line.getUnitCost()))
                        .toList());
    }

    void withdraw(ShopOrder order) {
        specialOrders.withdraw(order.getNumber());
    }
}
