package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

/** Pezzo con numero di serie assegnato all'ordine, con quelli con cui si puo' scambiare. */
public record OrderSerialResponse(
        UUID variantId, String title, String serial, String warehouseName, List<String> alternatives) {}
