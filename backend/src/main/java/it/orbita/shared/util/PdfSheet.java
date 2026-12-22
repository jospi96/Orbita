package it.orbita.shared.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.jspecify.annotations.Nullable;

/** Foglio A4 scritto dall'alto in basso, con le pagine nuove quando servono: fatture, offerte. */
public final class PdfSheet {

    public static final float MARGIN = 48;
    public static final float RIGHT = PDRectangle.A4.getWidth() - MARGIN;
    public static final float TEXT = 9;

    private static final PDFont REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDFont BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final float BOTTOM = 70;
    private static final float ROW = 14;

    private final PDDocument pdf;
    private PDPageContentStream page;
    private float y;
    private int pages;
    private @Nullable IntFunction<String> footer;

    private PdfSheet(PDDocument pdf) {
        this.pdf = pdf;
    }

    /** Cosa scrivere sul foglio. */
    @FunctionalInterface
    public interface Layout {
        void render(PdfSheet sheet) throws IOException;
    }

    /**
     * Compone il PDF.
     *
     * @param title nome del documento, per il messaggio di errore
     */
    public static byte[] write(String title, Layout layout) {
        try (PDDocument pdf = new PDDocument();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PdfSheet sheet = new PdfSheet(pdf);
            sheet.newPage();
            layout.render(sheet);
            sheet.closePage();
            pdf.save(bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("PDF non generato: " + title, e);
        }
    }

    // --- posizione -----------------------------------------------------------------------------

    /** Testo in fondo a ogni pagina, compresa quella aperta; riceve il numero della pagina, da 1. */
    public void footer(IntFunction<String> text) {
        footer = text;
    }

    private void closePage() throws IOException {
        if (footer != null) {
            y = MARGIN;
            left(footer.apply(pages), MARGIN);
        }
        page.close();
    }

    public void newPage() throws IOException {
        if (page != null) {
            closePage();
        }
        pages++;
        PDPage sheet = new PDPage(PDRectangle.A4);
        pdf.addPage(sheet);
        page = new PDPageContentStream(pdf, sheet);
        y = PDRectangle.A4.getHeight() - MARGIN;
    }

    /** Scende di una riga, su una pagina nuova se questa e' finita. */
    public void row() throws IOException {
        y -= ROW;
        if (y < BOTTOM) {
            newPage();
        }
    }

    /** Lascia spazio bianco per alcune righe. */
    public void space(int rows) {
        y -= rows * ROW;
    }

    /** Vero se nella pagina restano almeno queste righe. */
    public boolean fits(int rows) {
        return y - rows * ROW >= BOTTOM;
    }

    public void rule() throws IOException {
        y -= 5;
        page.setLineWidth(0.5f);
        page.moveTo(MARGIN, y);
        page.lineTo(RIGHT, y);
        page.stroke();
    }

    // --- testo ---------------------------------------------------------------------------------

    public void left(String text, float x) throws IOException {
        write(text, x, REGULAR, TEXT);
    }

    public void leftBold(String text, float x, float size) throws IOException {
        write(text, x, BOLD, size);
    }

    public void right(String text, float x) throws IOException {
        rightAligned(text, x, REGULAR, TEXT);
    }

    public void rightBold(String text, float x, float size) throws IOException {
        rightAligned(text, x, BOLD, size);
    }

    /** Testo a tutta larghezza su piu' righe; ogni riga scende prima di scrivere. */
    public void paragraph(String text, float size) throws IOException {
        for (String line : wrap(text, RIGHT - MARGIN, size)) {
            row();
            write(line, MARGIN, REGULAR, size);
        }
    }

    /** Divide il testo in righe che stanno nella larghezza indicata. */
    public List<String> wrap(String text, float maxWidth, float size) throws IOException {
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

    /** Importo all'italiana, es. "1.486,14". */
    public static String amount(BigDecimal value) {
        return String.format(Locale.ITALY, "%,.2f", value);
    }

    /** Numero senza zeri inutili, es. "7,5". */
    public static String number(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private void rightAligned(String text, float x, PDFont font, float size) throws IOException {
        write(text, x - width(LatinText.clean(text), font, size), font, size);
    }

    private void write(String text, float x, PDFont font, float size) throws IOException {
        page.beginText();
        page.setFont(font, size);
        page.newLineAtOffset(x, y);
        page.showText(LatinText.clean(text));
        page.endText();
    }

    private static float width(String text, PDFont font, float size) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }
}
