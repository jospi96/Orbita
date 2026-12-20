package it.orbita.ecommerce.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import it.orbita.ecommerce.dto.ExchangeRateResponse;

/** Cambi dall'euro, uguali per tutte le aziende. L'euro e' la valuta base dei prezzi del catalogo. */
public interface ExchangeRateService {

    String BASE_CURRENCY = "EUR";

    List<ExchangeRateResponse> list();

    /** Vero per l'euro e per le valute di cui si conosce il cambio. */
    boolean supports(String currency);

    /** Converte un importo in euro e arrotonda al centesimo. */
    BigDecimal convert(BigDecimal euros, String currency);

    /** Importo nella valuta indicata riportato in euro, per i filtri di prezzo. */
    BigDecimal toEuros(BigDecimal amount, String currency);

    void store(Map<String, BigDecimal> rates, LocalDate date, String source);

    /** Scarica i cambi del giorno dalla BCE; restituisce quante valute ha aggiornato. */
    int refreshFromEcb();
}
