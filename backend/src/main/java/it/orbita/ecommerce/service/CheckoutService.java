package it.orbita.ecommerce.service;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.CheckoutQuote;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.CheckoutResponse;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PlaceOrderRequest;

/**
 * Checkout dell'ospite: prenota la merce per i minuti impostati dal magazzino, calcola spedizione e
 * totale, crea l'ordine e lo fa proseguire secondo il metodo di pagamento.
 */
public interface CheckoutService {

    /**
     * Apre (o riprende) il checkout del carrello. Se la prenotazione e' ancora valida e il carrello
     * non e' cambiato si riprende con lo stesso timer, altrimenti la merce si prenota di nuovo.
     */
    CheckoutResponse start(String domain, String cartToken);

    CheckoutQuote quote(String domain, String cartToken, CheckoutQuoteRequest request);

    /** Crea l'ordine e svuota il carrello. */
    OrderResponse place(String domain, String cartToken, PlaceOrderRequest request, @Nullable String accountSession);

    /** Ordine letto con il link dell'ospite. */
    OrderResponse order(String domain, String orderToken);
}
