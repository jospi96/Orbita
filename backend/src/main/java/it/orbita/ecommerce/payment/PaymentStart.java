package it.orbita.ecommerce.payment;

import java.time.Duration;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Esito dell'avvio di un pagamento.
 *
 * @param flow come prosegue l'ordine
 * @param holdFor per i pagamenti differiti e online: per quanto resta prenotata la merce prima dell'annullo automatico
 * @param instructions informazioni per il cliente (es. IBAN e causale), copiate sull'ordine
 * @param reference identificativo del pagamento presso il provider (es. PaymentIntent di Stripe), salvato sull'ordine
 * @param action dati per far pagare il cliente nel browser (es. chiave pubblica e client secret, link di
 *     approvazione): si restituiscono una volta sola e non si salvano
 */
public record PaymentStart(
        PaymentFlow flow,
        @Nullable Duration holdFor,
        Map<String, String> instructions,
        @Nullable String reference,
        Map<String, String> action) {

    public PaymentStart(PaymentFlow flow, @Nullable Duration holdFor, Map<String, String> instructions) {
        this(flow, holdFor, instructions, null, Map.of());
    }

    public enum PaymentFlow {
        /** Si attende un pagamento che conferma qualcuno (bonifico): l'ordine resta in attesa. */
        DEFERRED,
        /** Si paga alla consegna o al ritiro: l'ordine passa subito in preparazione. */
        ON_DELIVERY,
        /** Il cliente paga subito online; il provider conferma con il ritorno o con un webhook. */
        ONLINE
    }
}
