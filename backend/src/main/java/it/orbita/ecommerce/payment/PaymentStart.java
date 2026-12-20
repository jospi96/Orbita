package it.orbita.ecommerce.payment;

import java.time.Duration;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Esito dell'avvio di un pagamento.
 *
 * @param flow come prosegue l'ordine
 * @param holdFor per i pagamenti differiti: per quanto resta prenotata la merce prima dell'annullo automatico
 * @param instructions informazioni per il cliente (es. IBAN e causale), copiate sull'ordine
 */
public record PaymentStart(PaymentFlow flow, @Nullable Duration holdFor, Map<String, String> instructions) {

    public enum PaymentFlow {
        /** Si attende un pagamento che conferma qualcuno (bonifico): l'ordine resta in attesa. */
        DEFERRED,
        /** Si paga alla consegna o al ritiro: l'ordine passa subito in preparazione. */
        ON_DELIVERY
    }
}
