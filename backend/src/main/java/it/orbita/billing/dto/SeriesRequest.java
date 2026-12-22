package it.orbita.billing.dto;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.DocumentType;

/**
 * @param type non si cambia dopo la creazione
 * @param storefrontId insegna che usa la serie; nullo = tutte quelle senza una serie propria
 * @param pattern forma del numero: {@code {n}} e' il contatore, {@code {yyyy}} l'anno
 * @param nextNumber prossimo numero, per continuare la numerazione di un altro programma; nullo = non cambia
 */
public record SeriesRequest(
        @NotBlank @Size(max = 60) String name,
        @NotNull DocumentType type,
        @Nullable UUID storefrontId,

        @NotNull @Pattern(regexp = "[A-Za-z0-9/_.{}-]{3,20}")
        String pattern,

        boolean yearlyReset,
        @Nullable @Min(1) @Max(9_999_999) Long nextNumber) {}
