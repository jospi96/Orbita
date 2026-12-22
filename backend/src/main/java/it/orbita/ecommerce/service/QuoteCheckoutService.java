package it.orbita.ecommerce.service;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.CheckoutQuote;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PublicQuoteResponse;
import it.orbita.ecommerce.dto.QuoteAcceptRequest;
import it.orbita.ecommerce.dto.QuoteExtensionRequest;
import it.orbita.ecommerce.dto.QuoteOrderRequest;

/** Il preventivo dal lato del cliente, aperto con il link segreto. */
public interface QuoteCheckoutService {

    PublicQuoteResponse get(String domain, String token);

    PublicQuoteResponse accept(String domain, String token, QuoteAcceptRequest request);

    PublicQuoteResponse askExtension(String domain, String token, QuoteExtensionRequest request);

    /** Totale con la consegna, il paese e il pagamento scelti finora. */
    CheckoutQuote summary(String domain, String token, CheckoutQuoteRequest request);

    /** Crea l'ordine: prenota la merce del magazzino e avvia il pagamento. */
    OrderResponse order(String domain, String token, QuoteOrderRequest request, @Nullable String accountSession);
}
