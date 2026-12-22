package it.orbita.billing.util;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.DocumentLine;
import it.orbita.billing.entity.Recipient;
import it.orbita.billing.entity.Seller;
import it.orbita.billing.entity.VatSummary;
import it.orbita.shared.util.PdfSheet;

/** Copia di cortesia in PDF, da leggere e stampare: il documento fiscale e' il file XML passato dallo SDI. */
public final class CourtesyPdf {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final float MARGIN = PdfSheet.MARGIN;
    private static final float RIGHT = PdfSheet.RIGHT;
    private static final float TEXT = PdfSheet.TEXT;
    private static final float QUANTITY = 365;
    private static final float PRICE = 445;
    private static final float RATE = 485;

    private final PdfSheet sheet;

    private CourtesyPdf(PdfSheet sheet) {
        this.sheet = sheet;
    }

    public static byte[] write(BillingDocument document) {
        return PdfSheet.write("documento " + document.getNumber(), sheet -> new CourtesyPdf(sheet).render(document));
    }

    private void render(BillingDocument document) throws IOException {
        header(document);
        lines(document);
        totals(document);
        sheet.space(1);
        sheet.paragraph(
                "Copia di cortesia senza valore fiscale. L'originale è la fattura elettronica trasmessa al Sistema"
                        + " di Interscambio, che il cliente trova anche nella sua area riservata dell'Agenzia delle"
                        + " Entrate.",
                TEXT - 1);
    }

    private void header(BillingDocument document) throws IOException {
        Seller seller = document.getSeller();
        sheet.leftBold(seller.getName(), MARGIN, 13);
        String title = document.getType().label() + " n. " + document.getNumber();
        sheet.rightBold(title, RIGHT, 13);
        sheet.row();
        sheet.left(seller.getLine(), MARGIN);
        sheet.right("Data " + DATE.format(document.getIssueDate()), RIGHT);
        sheet.row();
        sheet.left(seller.getPostalCode() + " " + seller.getCity() + " (" + seller.getProvince() + ")", MARGIN);
        if (document.getSubject() == null) {
            sheet.right("Ordine " + document.getOrderNumber(), RIGHT);
        }
        sheet.row();
        sheet.left("Partita IVA IT" + seller.getVatId(), MARGIN);
        BillingDocument related = document.getRelated();
        if (related != null) {
            sheet.right(
                    "Riferita alla fattura " + related.getNumber() + " del " + DATE.format(related.getIssueDate()),
                    RIGHT);
        }
        sheet.space(2);
        recipient(document.getRecipient());
        if (document.getSubject() != null) {
            sheet.paragraph("Oggetto: " + document.getSubject(), TEXT);
        }
        sheet.space(1);
    }

    private void recipient(Recipient recipient) throws IOException {
        sheet.leftBold("Cliente", MARGIN, TEXT);
        List<String> details = new ArrayList<>();
        details.add(recipient.getName());
        details.add(recipient.getLine());
        details.add(Stream.of(
                        recipient.getPostalCode(),
                        recipient.getCity(),
                        recipient.getProvince(),
                        recipient.isItalian() ? null : recipient.getCountry())
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" ")));
        if (recipient.getVatId() != null) {
            details.add("Partita IVA " + recipient.getVatId());
        }
        if (recipient.getTaxCode() != null) {
            details.add("Codice fiscale " + recipient.getTaxCode());
        }
        for (String detail : details) {
            for (String line : sheet.wrap(detail, RIGHT - MARGIN, TEXT)) {
                sheet.row();
                sheet.left(line, MARGIN);
            }
        }
        sheet.row();
    }

    private void lines(BillingDocument document) throws IOException {
        tableHeader();
        for (DocumentLine line : document.getLines()) {
            List<String> description = sheet.wrap(description(line), QUANTITY - MARGIN - 60, TEXT);
            if (!sheet.fits(description.size())) {
                sheet.newPage();
                tableHeader();
            }
            sheet.row();
            String unit = line.getUnit() == null ? "" : " " + line.getUnit();
            sheet.right(PdfSheet.number(line.getQuantity()) + unit, QUANTITY);
            sheet.right(PdfSheet.amount(line.getUnitPrice()), PRICE);
            sheet.right(percent(line.getRate()), RATE);
            sheet.right(PdfSheet.amount(line.getTotal()), RIGHT);
            sheet.left(description.getFirst(), MARGIN);
            for (String rest : description.subList(1, description.size())) {
                sheet.row();
                sheet.left(rest, MARGIN);
            }
        }
        sheet.rule();
    }

    private void tableHeader() throws IOException {
        sheet.row();
        sheet.leftBold("Descrizione", MARGIN, TEXT);
        sheet.rightBold("Quantità", QUANTITY, TEXT);
        sheet.rightBold("Prezzo", PRICE, TEXT);
        sheet.rightBold("IVA", RATE, TEXT);
        sheet.rightBold("Totale", RIGHT, TEXT);
        sheet.rule();
    }

    private void totals(BillingDocument document) throws IOException {
        for (VatSummary vat : document.getVatSummary()) {
            sheet.row();
            String place = vat.isForeignVat() ? " " + document.getRecipient().getCountry() : "";
            String note = vat.getNature() == null || vat.isForeignVat() ? "" : " (" + reference(vat) + ")";
            sheet.left(
                    "IVA" + place + " " + percent(vat.getRate()) + " su " + PdfSheet.amount(vat.getTaxable()) + note,
                    MARGIN);
            sheet.right(PdfSheet.amount(vat.getVat()), RIGHT);
        }
        amount("Imponibile", document.getTaxable());
        amount("IVA", document.getVat());
        sheet.row();
        sheet.rightBold("Totale EUR", RATE, TEXT + 2);
        sheet.rightBold(PdfSheet.amount(document.getTotal()), RIGHT, TEXT + 2);
        if (document.getStampDuty().signum() > 0) {
            amount("Imposta di bollo assolta in modo virtuale", document.getStampDuty());
        }
        payment(document);
        if (document.getReason() != null) {
            sheet.paragraph("Motivo: " + document.getReason(), TEXT);
        }
    }

    private void payment(BillingDocument document) throws IOException {
        if (document.getDueOn() == null) {
            return;
        }
        sheet.space(1);
        sheet.row();
        sheet.leftBold("Da pagare entro il " + DATE.format(document.getDueOn()), MARGIN, TEXT);
        if (document.getIban() != null) {
            sheet.row();
            sheet.left("Bonifico su IBAN " + document.getIban(), MARGIN);
        }
    }

    private static String description(DocumentLine line) {
        return line.getPurchaseOrder() == null
                ? line.getDescription()
                : line.getDescription() + " (vostro ordine " + line.getPurchaseOrder() + ")";
    }

    private static String reference(VatSummary vat) {
        return vat.getNote() == null ? vat.getNature() : vat.getNature() + ", " + vat.getNote();
    }

    private void amount(String label, BigDecimal value) throws IOException {
        sheet.row();
        sheet.right(label, RATE);
        sheet.right(PdfSheet.amount(value), RIGHT);
    }

    private static String percent(BigDecimal rate) {
        return PdfSheet.number(rate) + "%";
    }
}
