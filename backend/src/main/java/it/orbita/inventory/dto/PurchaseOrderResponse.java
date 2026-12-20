package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.PurchaseOrderStatus;

/** Ordine al fornitore; {@code total} somma quantita' per costo delle righe con un costo. */
public record PurchaseOrderResponse(
        UUID id,
        String number,
        UUID supplierId,
        String supplierName,
        @Nullable String supplierEmail,
        UUID warehouseId,
        String warehouseName,
        PurchaseOrderStatus status,
        @Nullable LocalDate expectedOn,
        @Nullable String note,
        Instant createdAt,
        BigDecimal total,
        List<PurchaseOrderLineResponse> lines) {}
