package it.orbita.ecommerce.payment;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import it.orbita.extension.spi.ExtensionSetting;

/**
 * Bonifico bancario: l'ordine resta in attesa con la merce prenotata finche' l'azienda segna il
 * pagamento come arrivato. Dopo i giorni impostati (7 di base) l'ordine si annulla da solo.
 */
@Component
public class BankTransferPayment implements PaymentMethod {

    public static final String CODE = "PAYMENT_BANK_TRANSFER";
    static final int DEFAULT_DAYS = 7;
    static final int MAX_DAYS = 60;

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "Bonifico bancario";
    }

    @Override
    public String description() {
        return "Il cliente paga con bonifico; la merce resta prenotata fino all'arrivo del pagamento.";
    }

    @Override
    public List<ExtensionSetting> settings() {
        return List.of(
                ExtensionSetting.required("beneficiary", "Intestatario del conto"),
                ExtensionSetting.required("iban", "IBAN"),
                ExtensionSetting.optional("bank", "Banca"),
                ExtensionSetting.optional("bic", "BIC/SWIFT"),
                ExtensionSetting.optional("days", "Giorni per pagare prima dell'annullo (7 se vuoto)"));
    }

    @Override
    public PaymentStart start(PaymentContext context, Map<String, String> configuration) {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("beneficiary", configuration.getOrDefault("beneficiary", context.companyName()));
        info.put("iban", configuration.getOrDefault("iban", "").replace(" ", ""));
        putIfPresent(info, "bank", configuration.get("bank"));
        putIfPresent(info, "bic", configuration.get("bic"));
        info.put("reference", "Ordine " + context.orderNumber());
        return new PaymentStart(PaymentStart.PaymentFlow.DEFERRED, Duration.ofDays(days(configuration)), info);
    }

    static int days(Map<String, String> configuration) {
        String value = configuration.get("days");
        if (value == null || value.isBlank()) {
            return DEFAULT_DAYS;
        }
        try {
            int days = Integer.parseInt(value.trim());
            return days < 1 || days > MAX_DAYS ? DEFAULT_DAYS : days;
        } catch (NumberFormatException e) {
            return DEFAULT_DAYS;
        }
    }

    private static void putIfPresent(Map<String, String> info, String key, String value) {
        if (value != null && !value.isBlank()) {
            info.put(key, value.trim());
        }
    }
}
