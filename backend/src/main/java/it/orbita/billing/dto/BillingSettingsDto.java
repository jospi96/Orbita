package it.orbita.billing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.VatRuleDto;

/**
 * Regole di fatturazione dell'azienda.
 *
 * @param receiptsEnabled registra tra i corrispettivi le vendite senza fattura
 * @param autoSend manda da soli i documenti allo SDI, se c'e' un intermediario attivo
 * @param stampDuty indica il bollo sui documenti senza IVA sopra 77,47 euro
 * @param zeroRateNature codice natura dei prodotti venduti in Italia con aliquota zero
 * @param iban conto su cui pagare le fatture con scadenza
 */
public record BillingSettingsDto(
        @NotNull @Valid SellerDto seller,
        boolean receiptsEnabled,
        boolean autoSend,
        boolean stampDuty,
        @NotNull @Pattern(regexp = VatRuleDto.NATURE) String zeroRateNature,
        @Nullable @Size(max = 100) String zeroRateNote,
        @Nullable @Size(max = 42) String iban) {}
