package it.orbita.ecommerce.dto;

import java.util.Set;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Impostazioni di un'insegna: lingue e valute in vendita, percorso del negozio e dati del footer. */
public record StorefrontRequest(
        @NotBlank @Size(max = 100) String name,
        boolean active,
        @NotBlank @Size(max = 50) String basePath,
        @NotBlank @Pattern(regexp = "[a-z]{2}") String defaultLanguage,
        @NotEmpty Set<@Pattern(regexp = "[a-z]{2}") String> languages,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String defaultCurrency,
        @NotEmpty Set<@Pattern(regexp = "[A-Z]{3}") String> currencies,
        @Nullable @Size(max = 200) String companyName,
        @Nullable @Size(max = 30) String vatId,
        @Nullable @Size(max = 300) String address,
        @Nullable @Email @Size(max = 200) String email,
        @Nullable @Size(max = 50) String phone,
        @Nullable @Size(max = 1000) String footerText) {}
