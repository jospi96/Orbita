package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.util.List;

import it.orbita.payroll.dto.PensionFundRequest;
import it.orbita.payroll.model.PensionBase;
import it.orbita.payroll.model.PensionPeriod;

/** Fondi di categoria dei contratti proposti da Orbita, gia' compilati; l'IBAN lo aggiunge l'azienda. */
public final class PensionFundTemplates {

    private static final BigDecimal WHOLE = new BigDecimal(100);
    private static final String NOTE =
            "Percentuali raccolte dai siti dei fondi a dicembre 2026: confrontale con la nota informativa del fondo.";

    private PensionFundTemplates() {}

    public static List<PensionFundRequest> all() {
        return List.of(
                fund("Cometa (metalmeccanici)", PensionBase.BASE_PAY, "1.2", "2", 20, "{cf}{azienda}*{anno}{periodo}"),
                fund("Fon.Te. (commercio)", PensionBase.SEVERANCE_PAY, "0.55", "1.55", 16, "{cf}_{azienda}_T{periodo}"),
                fund(
                        "Fon.Te. (acconciatura ed estetica)",
                        PensionBase.SEVERANCE_PAY,
                        "1",
                        "1",
                        16,
                        "{cf}_{azienda}_T{periodo}"));
    }

    private static PensionFundRequest fund(
            String name, PensionBase base, String employee, String company, int dueDay, String reference) {
        return new PensionFundRequest(
                name,
                null,
                null,
                base,
                new BigDecimal(employee),
                new BigDecimal(company),
                WHOLE,
                PensionPeriod.QUARTER,
                dueDay,
                reference,
                NOTE);
    }
}
