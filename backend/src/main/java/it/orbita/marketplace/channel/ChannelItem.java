package it.orbita.marketplace.channel;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import it.orbita.marketplace.util.Gtins;
import it.orbita.marketplace.util.Texts;
import it.orbita.product.dto.PublicOption;

/**
 * Variante pronta per un canale.
 *
 * @param sku codice con cui il canale la riconosce, solo lettere e cifre
 * @param groupCode codice del prodotto, uguale per tutte le sue varianti
 * @param description testo semplice
 * @param link pagina del negozio
 * @param images indirizzi completi, la foto della variante per prima
 * @param price IVA inclusa
 * @param quantity pezzi da offrire, gia' tolta la scorta tenuta da parte
 * @param category categoria del canale, se l'azienda l'ha indicata
 */
public record ChannelItem(
        UUID variantId,
        String sku,
        String groupCode,
        String title,
        String description,
        String link,
        List<String> images,
        BigDecimal price,
        String currency,
        int quantity,
        @Nullable String brand,
        @Nullable String barcode,
        List<PublicOption> options,
        @Nullable String category) {

    /** Il codice a barre, se e' un vero EAN/UPC: i canali rifiutano quelli interni. */
    public Optional<String> gtin() {
        return Gtins.isValid(barcode) ? Optional.of(barcode) : Optional.empty();
    }

    /** Cambia quando cambia la scheda; prezzo e quantita' si aggiornano a parte. */
    public String fingerprint() {
        String content = String.join(
                "\u001f",
                title,
                description,
                String.join(" ", images),
                String.valueOf(brand),
                String.valueOf(barcode),
                String.valueOf(category),
                options.toString());
        return UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Titolo con le scelte della variante, es. "Maglietta - M, Rosso", non oltre {@code max} caratteri. */
    public String titleWithOptions(int max) {
        String choices = options.stream().map(PublicOption::value).collect(Collectors.joining(", "));
        String full = choices.isEmpty() ? title : title + " - " + choices;
        return Texts.cut(full, max);
    }
}
