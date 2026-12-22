package it.orbita.billing.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.dto.ReceiptDayResponse;
import it.orbita.billing.dto.ReceiptRegisterResponse;
import it.orbita.billing.dto.VatSummaryResponse;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.VatSummary;
import it.orbita.billing.model.DocumentType;

/** Esportazioni per il commercialista: separatore ";" e virgola decimale, come le apre Excel in italiano. */
public final class BillingCsv {

    /** Fa riconoscere a Excel gli accenti. */
    private static final String BOM = "\uFEFF";

    private BillingCsv() {}

    /** Una riga per documento e aliquota; le note di credito hanno importi negativi. */
    public static String documents(List<BillingDocument> documents) {
        StringBuilder csv = new StringBuilder(BOM);
        row(
                csv,
                "Tipo",
                "Numero",
                "Data",
                "Ordine",
                "Fattura collegata",
                "Cliente",
                "Partita IVA",
                "Codice fiscale",
                "Paese",
                "Aliquota",
                "Natura",
                "IVA estera",
                "Imponibile",
                "Imposta",
                "Totale",
                "Stato SDI");
        for (BillingDocument document : documents) {
            boolean credit = document.getType() == DocumentType.CREDIT_NOTE;
            for (VatSummary vat : document.getVatSummary()) {
                VatSummary signed = credit ? vat.negated() : vat;
                row(
                        csv,
                        document.getType().code(),
                        document.getNumber(),
                        document.getIssueDate().toString(),
                        document.getOrderNumber(),
                        document.getRelated() == null
                                ? ""
                                : document.getRelated().getNumber(),
                        document.getRecipient().getName(),
                        document.getRecipient().getVatId(),
                        document.getRecipient().getTaxCode(),
                        document.getRecipient().getCountry(),
                        amount(signed.getRate()),
                        signed.getNature(),
                        signed.isForeignVat() ? "si" : "no",
                        amount(signed.getTaxable()),
                        amount(signed.getVat()),
                        amount(signed.getGross()),
                        document.getSdiStatus().name());
            }
        }
        return csv.toString();
    }

    /** Registro dei corrispettivi: una riga per giorno e aliquota. */
    public static String receipts(ReceiptRegisterResponse register) {
        StringBuilder csv = new StringBuilder(BOM);
        row(csv, "Data", "Aliquota", "Natura", "IVA estera", "Corrispettivo", "Imponibile", "Imposta");
        for (ReceiptDayResponse day : register.days()) {
            for (VatSummaryResponse vat : day.vat()) {
                row(
                        csv,
                        day.date().toString(),
                        amount(vat.rate()),
                        vat.nature(),
                        vat.foreignVat() ? "si" : "no",
                        amount(vat.taxable().add(vat.vat())),
                        amount(vat.taxable()),
                        amount(vat.vat()));
            }
        }
        return csv.toString();
    }

    private static void row(StringBuilder csv, @Nullable String... values) {
        csv.append(Arrays.stream(values).map(BillingCsv::cell).collect(Collectors.joining(";")))
                .append("\r\n");
    }

    private static String amount(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Un testo del cliente che comincia come una formula si neutralizza con un apostrofo. */
    private static String cell(@Nullable String value) {
        if (value == null) {
            return "";
        }
        String safe = value.matches("(?s)[=+@\\t\\r].*|-(?![\\d,]+$).*") ? "'" + value : value;
        return safe.matches("(?s).*[;\"\\r\\n].*") ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
    }
}
