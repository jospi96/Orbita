package it.orbita.billing.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.DocumentLine;
import it.orbita.billing.entity.Recipient;
import it.orbita.billing.entity.Seller;
import it.orbita.billing.entity.VatSummary;

/** Copia di cortesia in PDF, da leggere e stampare: il documento fiscale e' il file XML passato dallo SDI. */
public final class CourtesyPdf {

    private static final PDFont REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDFont BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final float MARGIN = 48;
    private static final float RIGHT = PDRectangle.A4.getWidth() - MARGIN;
    private static final float BOTTOM = 70;
    private static final float TEXT = 9;
    private static final float ROW = 14;
    private static final float QUANTITY = 365;
    private static final float PRICE = 445;
    private static final float RATE = 485;

    private final PDDocument pdf;
    private PDPageContentStream page;
    private float y;

    private CourtesyPdf(PDDocument pdf) {
        this.pdf = pdf;
    }

    public static byte[] write(BillingDocument document) {
        try (PDDocument pdf = new PDDocument();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            CourtesyPdf layout = new CourtesyPdf(pdf);
            layout.render(document);
            layout.page.close();
            pdf.save(bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("PDF del documento " + document.getNumber() + " non generato", e);
        }
    }

    private void render(BillingDocument document) throws IOException {
        newPage();
        header(document);
        lines(document);
        totals(document);
        y -= ROW;
        for (String line : wrap(
                "Copia di cortesia senza valore fiscale. L'originale è la fattura elettronica trasmessa al Sistema"
                        + " di Interscambio, che il cliente trova anche nella sua area riservata dell'Agenzia delle"
                        + " Entrate.",
                RIGHT - MARGIN,
                TEXT - 1)) {
            row();
            left(line, MARGIN, REGULAR, TEXT - 1);
        }
    }

    private void header(BillingDocument document) throws IOException {
        Seller seller = document.getSeller();
        left(seller.getName(), MARGIN, BOLD, 13);
        String title = document.getType().label() + " n. " + document.getNumber();
        right(title, RIGHT, BOLD, 13);
        row();
        left(seller.getLine(), MARGIN, REGULAR, TEXT);
        right("Data " + DATE.format(document.getIssueDate()), RIGHT, REGULAR, TEXT);
        row();
        left(
                seller.getPostalCode() + " " + seller.getCity() + " (" + seller.getProvince() + ")",
                MARGIN,
                REGULAR,
                TEXT);
        right("Ordine " + document.getOrderNumber(), RIGHT, REGULAR, TEXT);
        row();
        left("Partita IVA IT" + seller.getVatId(), MARGIN, REGULAR, TEXT);
        BillingDocument related = document.getRelated();
        if (related != null) {
            right(
                    "Riferita alla fattura " + related.getNumber() + " del " + DATE.format(related.getIssueDate()),
                    RIGHT,
                    REGULAR,
                    TEXT);
        }
        y -= 2 * ROW;
        recipient(document.getRecipient());
        y -= ROW;
    }

    private void recipient(Recipient recipient) throws IOException {
        left("Cliente", MARGIN, BOLD, TEXT);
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
            for (String line : wrap(detail, RIGHT - MARGIN, TEXT)) {
                row();
                left(line, MARGIN, REGULAR, TEXT);
            }
        }
        row();
    }

    private void lines(BillingDocument document) throws IOException {
        tableHeader();
        for (DocumentLine line : document.getLines()) {
            List<String> description = wrap(line.getDescription(), QUANTITY - MARGIN - 40, TEXT);
            if (y - description.size() * ROW < BOTTOM) {
                newPage();
                tableHeader();
            }
            row();
            right(Integer.toString(line.getQuantity()), QUANTITY, REGULAR, TEXT);
            right(euro(line.getUnitPrice()), PRICE, REGULAR, TEXT);
            right(percent(line.getRate()), RATE, REGULAR, TEXT);
            right(euro(line.getTotal()), RIGHT, REGULAR, TEXT);
            left(description.getFirst(), MARGIN, REGULAR, TEXT);
            for (String rest : description.subList(1, description.size())) {
                row();
                left(rest, MARGIN, REGULAR, TEXT);
            }
        }
        rule();
    }

    private void tableHeader() throws IOException {
        row();
        left("Descrizione", MARGIN, BOLD, TEXT);
        right("Quantità", QUANTITY, BOLD, TEXT);
        right("Prezzo", PRICE, BOLD, TEXT);
        right("IVA", RATE, BOLD, TEXT);
        right("Totale", RIGHT, BOLD, TEXT);
        rule();
    }

    private void totals(BillingDocument document) throws IOException {
        for (VatSummary vat : document.getVatSummary()) {
            row();
            String place = vat.isForeignVat() ? " " + document.getRecipient().getCountry() : "";
            String note = vat.getNature() == null || vat.isForeignVat() ? "" : " (" + reference(vat) + ")";
            left(
                    "IVA" + place + " " + percent(vat.getRate()) + " su " + euro(vat.getTaxable()) + note,
                    MARGIN,
                    REGULAR,
                    TEXT);
            right(euro(vat.getVat()), RIGHT, REGULAR, TEXT);
        }
        amount("Imponibile", document.getTaxable(), REGULAR, TEXT);
        amount("IVA", document.getVat(), REGULAR, TEXT);
        amount("Totale EUR", document.getTotal(), BOLD, TEXT + 2);
        if (document.getStampDuty().signum() > 0) {
            amount("Imposta di bollo assolta in modo virtuale", document.getStampDuty(), REGULAR, TEXT);
        }
        if (document.getReason() != null) {
            for (String line : wrap("Motivo: " + document.getReason(), RIGHT - MARGIN, TEXT)) {
                row();
                left(line, MARGIN, REGULAR, TEXT);
            }
        }
    }

    private static String reference(VatSummary vat) {
        return vat.getNote() == null ? vat.getNature() : vat.getNature() + ", " + vat.getNote();
    }

    private void amount(String label, BigDecimal value, PDFont font, float size) throws IOException {
        row();
        right(label, RATE, font, size);
        right(euro(value), RIGHT, font, size);
    }

    private void newPage() throws IOException {
        if (page != null) {
            page.close();
        }
        PDPage sheet = new PDPage(PDRectangle.A4);
        pdf.addPage(sheet);
        page = new PDPageContentStream(pdf, sheet);
        y = PDRectangle.A4.getHeight() - MARGIN;
    }

    private void row() throws IOException {
        y -= ROW;
        if (y < BOTTOM) {
            newPage();
        }
    }

    private void rule() throws IOException {
        y -= 5;
        page.setLineWidth(0.5f);
        page.moveTo(MARGIN, y);
        page.lineTo(RIGHT, y);
        page.stroke();
    }

    private void left(String text, float x, PDFont font, float size) throws IOException {
        page.beginText();
        page.setFont(font, size);
        page.newLineAtOffset(x, y);
        page.showText(LatinText.clean(text));
        page.endText();
    }

    private void right(String text, float x, PDFont font, float size) throws IOException {
        left(text, x - width(LatinText.clean(text), font, size), font, size);
    }

    private static float width(String text, PDFont font, float size) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }

    private static List<String> wrap(String text, float maxWidth, float size) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : LatinText.clean(text).split(" ")) {
            if (!line.isEmpty() && width(line + " " + word, REGULAR, size) > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    private static String euro(BigDecimal amount) {
        return String.format(Locale.ITALY, "%,.2f", amount);
    }

    private static String percent(BigDecimal rate) {
        return rate.stripTrailingZeros().toPlainString().replace('.', ',') + "%";
    }
}
