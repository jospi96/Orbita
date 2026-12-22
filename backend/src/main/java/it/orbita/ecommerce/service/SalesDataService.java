package it.orbita.ecommerce.service;

import java.time.Instant;
import java.util.List;

import it.orbita.ecommerce.dto.SaleData;

/** Vendite del negozio per i report. */
public interface SalesDataService {

    /**
     * Ordini incassati tra {@code from} (compreso) e {@code to} (escluso), dal primo; gli annullati non
     * contano. I rimborsi si tolgono dall'ordine a cui si riferiscono, anche se fatti dopo.
     */
    List<SaleData> sales(Instant from, Instant to);
}
