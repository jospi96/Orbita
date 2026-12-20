package it.orbita.inventory.service;

import java.util.List;
import java.util.UUID;

import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.dto.WarehouseResponse;

/** Magazzini dell'azienda corrente, in ordine di priorita'. */
public interface WarehouseService {

    List<WarehouseResponse> list();

    WarehouseResponse create(WarehouseRequest request);

    WarehouseResponse update(UUID id, WarehouseRequest request);
}
