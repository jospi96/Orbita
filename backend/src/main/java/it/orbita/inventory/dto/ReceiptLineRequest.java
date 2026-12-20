package it.orbita.inventory.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Merce arrivata per una riga; lotto, scadenza e numeri di serie per i prodotti che li seguono. */
public record ReceiptLineRequest(
        @NotNull UUID lineId,
        @Min(1) int quantity,
        @Size(max = 64) @Nullable String lotCode,
        @Nullable LocalDate expiresOn,
        @Nullable @Size(max = 1000) List<@NotBlank @Size(max = 100) String> serials) {

    public List<String> serialsOrEmpty() {
        return serials == null ? List.of() : serials;
    }
}
