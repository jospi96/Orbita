package it.orbita.ecommerce.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.extension.spi.ExtensionSetting;

/**
 * Pagamento alla consegna (contrassegno) o al ritiro in sede: l'ordine e' confermato subito e la
 * merce si scarica dal magazzino. Il supplemento facoltativo si somma al totale.
 */
@Component
public class CashOnDeliveryPayment implements PaymentMethod {

    public static final String CODE = "PAYMENT_CASH_ON_DELIVERY";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "Pagamento alla consegna";
    }

    @Override
    public String description() {
        return "Contrassegno al corriere oppure pagamento al ritiro in sede, con supplemento facoltativo.";
    }

    @Override
    public List<ExtensionSetting> settings() {
        return List.of(ExtensionSetting.optional("fee", "Supplemento in euro IVA inclusa (es. 3,50)"));
    }

    @Override
    public boolean supports(DeliveryMethod delivery) {
        return delivery != DeliveryMethod.NONE;
    }

    @Override
    public BigDecimal fee(Map<String, String> configuration) {
        String value = configuration.get("fee");
        if (value == null || value.isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            BigDecimal fee = new BigDecimal(value.trim().replace(',', '.'));
            return fee.signum() < 0 ? BigDecimal.ZERO : fee.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    @Override
    public PaymentStart start(PaymentContext context, Map<String, String> configuration) {
        return new PaymentStart(PaymentStart.PaymentFlow.ON_DELIVERY, null, Map.of());
    }
}
