package it.orbita.appearance.dto;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.appearance.model.UiTemplate;

/**
 * Tema da salvare. I colori sono esadecimali a 6 cifre e il font ammette solo lettere, numeri,
 * spazi, virgole e trattini: finiscono in variabili CSS e non devono poter iniettare altro.
 */
public record ThemeRequest(
        @NotNull UiTemplate template,

        @NotBlank @Pattern(regexp = COLOR, message = MESSAGE)
        String primaryColor,

        @NotBlank @Pattern(regexp = COLOR, message = MESSAGE)
        String secondaryColor,

        @NotBlank @Pattern(regexp = COLOR, message = MESSAGE)
        String backgroundColor,

        @NotBlank @Pattern(regexp = COLOR, message = MESSAGE)
        String surfaceColor,

        @NotBlank @Pattern(regexp = COLOR, message = MESSAGE)
        String textColor,

        @NotBlank @Size(max = 100) @Pattern(regexp = "[\\p{L}0-9 ,'-]+", message = "Font non valido")
        String fontFamily,

        @PositiveOrZero @Max(32) int radiusPx,
        @Nullable UUID logoId,
        @Nullable UUID faviconId,
        @Nullable UUID coverId) {

    static final String COLOR = "#[0-9a-fA-F]{6}";
    static final String MESSAGE = "Colore non valido: usare il formato #RRGGBB";
}
