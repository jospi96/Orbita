package it.orbita.ecommerce.service;

import java.util.Map;

import it.orbita.ecommerce.dto.OrderResponse;

/** Conferma dei pagamenti online (Stripe, PayPal): dal ritorno del cliente o dal webhook del provider. */
public interface OnlinePaymentService {

    /**
     * Il cliente e' tornato sulla pagina dell'ordine: si chiede al provider com'e' andato il pagamento
     * e, se e' riuscito, l'ordine passa a pagato. Un ordine gia' pagato o annullato resta com'e'.
     */
    OrderResponse confirm(String domain, String orderToken);

    /**
     * Notifica del provider. Se e' autentica e dice che un pagamento e' riuscito, l'ordine collegato
     * passa a pagato; le notifiche non valide o che non riguardano un pagamento si ignorano.
     *
     * @param headers intestazioni della richiesta, con il nome in minuscolo
     */
    void webhook(String domain, String paymentMethod, Map<String, String> headers, String body);
}
