package it.orbita.product.service;

import java.util.List;
import java.util.UUID;

import it.orbita.product.dto.BrandRequest;
import it.orbita.product.dto.BrandResponse;

/** Marchi dei produttori dell'azienda corrente. */
public interface BrandService {

    List<BrandResponse> list();

    BrandResponse create(BrandRequest request);

    BrandResponse update(UUID id, BrandRequest request);

    /** Cancella un marchio non usato da nessun prodotto. */
    void delete(UUID id);
}
