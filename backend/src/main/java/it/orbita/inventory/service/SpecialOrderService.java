package it.orbita.inventory.service;

import java.util.List;
import java.util.UUID;

import it.orbita.inventory.dto.SpecialOrderRequest;
import it.orbita.inventory.dto.SpecialOrderResponse;
import it.orbita.inventory.model.SpecialOrderStatus;

/** Articoli venduti che non sono in magazzino: compaiono nel report di riordino finche' non si ordinano. */
public interface SpecialOrderService {

    /** Aggiunge gli articoli di una vendita; ripetere la chiamata con lo stesso riferimento non fa nulla. */
    void request(String reference, List<SpecialOrderRequest> items);

    /** La vendita e' annullata: toglie gli articoli non ancora ordinati. */
    void withdraw(String reference);

    /** Segna un articolo come ordinato, o lo rimette tra quelli da ordinare. */
    SpecialOrderResponse changeStatus(UUID id, SpecialOrderStatus status);

    /** Articoli da ordinare, dal piu' vecchio, e poi quelli ordinati negli ultimi giorni. */
    List<SpecialOrderResponse> list();
}
