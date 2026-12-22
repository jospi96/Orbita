package it.orbita.ecommerce.payment;

import java.math.BigDecimal;
import java.util.Map;

import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.extension.model.ExtensionType;
import it.orbita.extension.spi.ExtensionProvider;

/**
 * Metodo di pagamento attivabile come estensione. Il checkout chiede al metodo quanto costa e come
 * prosegue l'ordine; i pagamenti online (Stripe, PayPal) si aggiungono con altre implementazioni.
 */
public interface PaymentMethod extends ExtensionProvider {

    @Override
    default ExtensionType type() {
        return ExtensionType.PAYMENT;
    }

    /** Vero se il metodo si puo' usare con questa consegna (es. il contrassegno vuole merce da consegnare). */
    default boolean supports(DeliveryMethod delivery) {
        return true;
    }

    /** Supplemento in euro IVA inclusa, letto dalla configurazione dell'azienda; zero se non c'e'. */
    default BigDecimal fee(Map<String, String> configuration) {
        return BigDecimal.ZERO;
    }

    /** Come prosegue l'ordine appena creato, con le istruzioni da mostrare al cliente. */
    PaymentStart start(PaymentContext context, Map<String, String> configuration);

    /**
     * Pagamenti online: chiede al provider com'e' andato il pagamento (e lo incassa, se serve,
     * come la cattura di PayPal). I metodi offline non lo usano.
     */
    default PaymentStatus confirm(String reference, Map<String, String> configuration) {
        throw new UnsupportedOperationException(code() + " non e' un pagamento online");
    }

    /**
     * Webhook del provider: se la notifica e' autentica e dice che un pagamento e' riuscito,
     * restituisce il riferimento del pagamento; altrimenti vuoto.
     */
    default java.util.Optional<String> paidByWebhook(
            Map<String, String> headers, String body, Map<String, String> configuration) {
        return java.util.Optional.empty();
    }

    /** Vero se il provider sa restituire i soldi; altrimenti il rimborso lo fa l'azienda a mano. */
    default boolean supportsRefunds() {
        return false;
    }

    /** Restituisce tutto o parte di un pagamento incassato; risponde con il riferimento del rimborso. */
    default String refund(PaymentRefund refund, Map<String, String> configuration) {
        throw new UnsupportedOperationException(code() + " non rimborsa da solo");
    }
}
