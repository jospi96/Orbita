package it.orbita.billing.util;

import java.util.List;

import it.orbita.billing.dto.ReceiptDayResponse;
import it.orbita.billing.dto.ReceiptRegisterResponse;
import it.orbita.billing.dto.VatSummaryResponse;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.VatSummary;
import it.orbita.billing.model.DocumentType;
import it.orbita.shared.util.Csv;

/** Esportazioni per il commercialista: separatore ";" e virgola decimale, come le apre Excel in italiano. */
public final class BillingCsv {

    private BillingCsv() {}

    /** Una riga per documento e aliquota; le note di credito hanno importi negativi. */
    public static String documents(List<BillingDocument> documents) {
        StringBuilder csv = new StringBuilder(Csv.BOM);
        Csv.row(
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
                Csv.row(
                        csv,
                        document.getType().code(),
                        document.getNumber(),
                        document.getIssueDate().toString(),
                        document.getOrderNumber() == null ? document.getSubject() : document.getOrderNumber(),
                        document.getRelated() == null
                                ? ""
                                : document.getRelated().getNumber(),
                        document.getRecipient().getName(),
                        document.getRecipient().getVatId(),
                        document.getRecipient().getTaxCode(),
                        document.getRecipient().getCountry(),
                        Csv.amount(signed.getRate()),
                        signed.getNature(),
                        signed.isForeignVat() ? "si" : "no",
                        Csv.amount(signed.getTaxable()),
                        Csv.amount(signed.getVat()),
                        Csv.amount(signed.getGross()),
                        document.getSdiStatus().name());
            }
        }
        return csv.toString();
    }

    /** Registro dei corrispettivi: una riga per giorno e aliquota. */
    public static String receipts(ReceiptRegisterResponse register) {
        StringBuilder csv = new StringBuilder(Csv.BOM);
        Csv.row(csv, "Data", "Aliquota", "Natura", "IVA estera", "Corrispettivo", "Imponibile", "Imposta");
        for (ReceiptDayResponse day : register.days()) {
            for (VatSummaryResponse vat : day.vat()) {
                Csv.row(
                        csv,
                        day.date().toString(),
                        Csv.amount(vat.rate()),
                        vat.nature(),
                        vat.foreignVat() ? "si" : "no",
                        Csv.amount(vat.taxable().add(vat.vat())),
                        Csv.amount(vat.taxable()),
                        Csv.amount(vat.vat()));
            }
        }
        return csv.toString();
    }
}
