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
}
