package it.orbita.workforce.listener;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.inventory.event.StockChanged;
import it.orbita.workforce.service.EquipmentRequestService;

/** Quando arriva merce mette da parte i pezzi per le richieste che li aspettano. */
@Component
class RestockListener {

    private final EquipmentRequestService requests;

    RestockListener(EquipmentRequestService requests) {
        this.requests = requests;
    }

    @ApplicationModuleListener
    void on(StockChanged event) {
        requests.restocked(event.tenantId(), event.variantId());
    }
}
