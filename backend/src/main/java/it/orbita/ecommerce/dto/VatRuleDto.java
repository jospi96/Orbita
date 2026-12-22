package it.orbita.ecommerce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.VatTreatment;

/**
 * Regola IVA per un paese di destinazione.
 *
 * @param country codice ISO; nullo = tutti gli altri paesi esteri
 * @param standardRate aliquota ordinaria del paese, se ai privati si applica la sua IVA
 * @param reducedRate aliquota per i prodotti che in Italia hanno un'aliquota ridotta; nulla = quella ordinaria
 * @param consumerNature codice natura per la fattura ai privati (es. N3.2 per l'OSS, N3.1 per l'esportazione)
 * @param businessTreatment vale solo se la partita IVA del cliente e' del paese di destinazione
 */
public record VatRuleDto(
        @Nullable @Pattern(regexp = "[A-Z]{2}") String country,
        @NotNull VatTreatment consumerTreatment,
        @Nullable @DecimalMin("0") @DecimalMax("50") BigDecimal standardRate,
        @Nullable @DecimalMin("0") @DecimalMax("50") BigDecimal reducedRate,
        @Nullable @Pattern(regexp = NATURE) String consumerNature,
        @Nullable @Size(max = 100) String consumerNote,
        @NotNull VatTreatment businessTreatment,
        @Nullable @Pattern(regexp = NATURE) String businessNature,
        @Nullable @Size(max = 100) String businessNote) {

    /** Codici natura della fattura elettronica: N1, N2.1 ... N7. */
    public static final String NATURE = "N[1-7](\\.[1-9])?";
}
