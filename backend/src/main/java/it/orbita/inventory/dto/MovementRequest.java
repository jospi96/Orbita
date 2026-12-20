package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.MovementType;

/**
 * Movimento manuale: carico ({@code RECEIPT}), reso ({@code RETURN}) o rettifica
 * ({@code ADJUSTMENT}). Per carico e reso {@code quantity} sono i pezzi che entrano; per la
 * rettifica e' la giacenza contata, che sostituisce quella registrata.
 *
 * <p>Per i prodotti con lotti il carico indica {@code lotCode} (e {@code expiresOn} se si seguono le
 * scadenze); con i numeri di serie il carico ne indica uno per pezzo in {@code serials}.
 */
public record MovementRequest(
        @NotNull MovementType type,
        @NotNull UUID warehouseId,
        @NotNull UUID variantId,
        @Min(0) int quantity,

        @DecimalMin("0") @Digits(integer = 8, fraction = 4) @Nullable
        BigDecimal unitCost,

        @Size(max = 500) @Nullable String note,
        @Size(max = 64) @Nullable String lotCode,
        @Nullable LocalDate expiresOn,
        @Nullable @Size(max = 1000) List<@NotBlank @Size(max = 100) String> serials) {

    public List<String> serialsOrEmpty() {
        return serials == null ? List.of() : serials;
    }
}
