package it.orbita.consulting.util;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.entity.Offer;
import it.orbita.consulting.entity.OfferLine;
import it.orbita.consulting.model.WorkUnit;
import it.orbita.shared.util.PdfSheet;

/** Offerta in PDF, da allegare all'email e scaricare dal link. */
public final class OfferPdf {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final float QUANTITY = 400;
    private static final float RATE = 475;
    private static final float DESCRIPTION_WIDTH = QUANTITY - PdfSheet.MARGIN - 70;

    private final PdfSheet sheet;

    private OfferPdf(PdfSheet sheet) {
        this.sheet = sheet;
    }

    /** Nomi e testi che non stanno nell'offerta. */
    public record Header(
            String companyName,
            @Nullable String letterhead,
            String clientName,
            @Nullable String clientVatId) {}

    public static byte[] write(Offer offer, Header header, LocalDate day) {
        return PdfSheet.write("offerta " + offer.getNumber(), sheet -> new OfferPdf(sheet).render(offer, header, day));
    }

    /** Condizioni di pagamento in parole, es. "30 giorni fine mese". */
    public static String payment(int days, boolean endOfMonth) {
        if (days == 0) {
            return endOfMonth ? "a fine mese" : "alla ricezione della fattura";
        }
        return days + " giorni " + (endOfMonth ? "fine mese" : "data fattura");
    }

    private void render(Offer offer, Header header, LocalDate day) throws IOException {
        head(offer, header, day);
        if (offer.getMessage() != null) {
            paragraphs(offer.getMessage());
            sheet.space(1);
        }
        lines(offer);
        conditions(offer);
    }

    private void head(Offer offer, Header header, LocalDate day) throws IOException {
        sheet.leftBold(header.companyName(), PdfSheet.MARGIN, 13);
        sheet.rightBold("Offerta n. " + offer.getNumber(), PdfSheet.RIGHT, 13);
        sheet.row();
        sheet.right("Data " + DATE.format(day), PdfSheet.RIGHT);
        if (header.letterhead() != null) {
            for (String line : header.letterhead().lines().toList()) {
                sheet.left(line, PdfSheet.MARGIN);
                sheet.row();
            }
        }
        sheet.space(1);
        sheet.leftBold("Spett.le " + header.clientName(), PdfSheet.MARGIN, PdfSheet.TEXT);
        if (header.clientVatId() != null) {
            sheet.row();
            sheet.left("Partita IVA " + header.clientVatId(), PdfSheet.MARGIN);
        }
        sheet.row();
        sheet.left("Alla cortese attenzione di " + offer.getContactName(), PdfSheet.MARGIN);
        sheet.space(1);
        for (String line : sheet.wrap(offer.getTitle(), PdfSheet.RIGHT - PdfSheet.MARGIN - 80, 11)) {
            sheet.row();
            sheet.leftBold(line, PdfSheet.MARGIN, 11);
        }
        sheet.row();
    }

    private void lines(Offer offer) throws IOException {
        tableHeader();
        for (OfferLine line : offer.getLines()) {
            String text = line.getEmployeeName() == null
                    ? line.getDescription()
                    : line.getEmployeeName() + ", " + line.getDescription();
            List<String> description = sheet.wrap(text, DESCRIPTION_WIDTH, PdfSheet.TEXT);
            if (!sheet.fits(description.size())) {
                sheet.newPage();
                tableHeader();
            }
            sheet.row();
            sheet.right(quantity(line), QUANTITY);
            sheet.right(PdfSheet.amount(line.getRate()), RATE);
            sheet.right(PdfSheet.amount(line.total()), PdfSheet.RIGHT);
            sheet.left(description.getFirst(), PdfSheet.MARGIN);
            for (String rest : description.subList(1, description.size())) {
                sheet.row();
                sheet.left(rest, PdfSheet.MARGIN);
            }
        }
        sheet.rule();
        sheet.row();
        sheet.rightBold("Totale EUR, IVA esclusa", RATE, PdfSheet.TEXT + 1);
        sheet.rightBold(PdfSheet.amount(offer.total()), PdfSheet.RIGHT, PdfSheet.TEXT + 1);
    }

    private void tableHeader() throws IOException {
        sheet.row();
        sheet.leftBold("Attività", PdfSheet.MARGIN, PdfSheet.TEXT);
        sheet.rightBold("Quantità", QUANTITY, PdfSheet.TEXT);
        sheet.rightBold("Tariffa", RATE, PdfSheet.TEXT);
        sheet.rightBold("Totale", PdfSheet.RIGHT, PdfSheet.TEXT);
        sheet.rule();
    }

    private void conditions(Offer offer) throws IOException {
        sheet.space(1);
        String period = period(offer);
        if (period != null) {
            sheet.paragraph("Periodo: " + period, PdfSheet.TEXT);
        }
        sheet.paragraph("Pagamento: " + payment(offer.getPaymentDays(), offer.isEndOfMonth()), PdfSheet.TEXT);
        sheet.paragraph("Offerta valida fino al " + DATE.format(offer.getValidUntil()), PdfSheet.TEXT);
        if (offer.getTerms() != null) {
            sheet.row();
            sheet.row();
            sheet.leftBold("Condizioni", PdfSheet.MARGIN, PdfSheet.TEXT);
            paragraphs(offer.getTerms());
        }
    }

    private void paragraphs(String text) throws IOException {
        for (String line : text.lines().toList()) {
            sheet.paragraph(line, PdfSheet.TEXT);
        }
    }

    private static String quantity(OfferLine line) {
        return line.getUnit() == WorkUnit.FIXED && line.getQuantity().compareTo(BigDecimal.ONE) == 0
                ? line.getUnit().label()
                : PdfSheet.number(line.getQuantity()) + " " + line.getUnit().label();
    }

    private static @Nullable String period(Offer offer) {
        LocalDate from = offer.getStartsOn();
        LocalDate to = offer.getEndsOn();
        if (from == null && to == null) {
            return null;
        }
        if (to == null) {
            return "dal " + DATE.format(from);
        }
        return (from == null ? "" : "dal " + DATE.format(from) + " ") + "al " + DATE.format(to);
    }
}
