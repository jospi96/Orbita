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

    /** Righe, testi ed etichette dentro i riquadri. */
    private static final float LINE = 13;

    private static final float SMALL = 8;
    private static final float LABEL = 6;
    private static final float PAD = 4;
    private static final float SHADE = 0.9f;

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

    /** Lascia uno stacco piccolo, in punti. */
    public void gap(float points) {
        y -= points;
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

    // --- riquadri ------------------------------------------------------------------------------

    /**
     * Riquadro con un'etichetta piccola sopra il valore.
     *
     * @param weight larghezza in proporzione agli altri della riga
     * @param strong vero per i valori da far risaltare
     */
    public record Cell(String label, String value, float weight, boolean strong) {

        public static Cell of(String label, @Nullable String value, float weight) {
            return new Cell(label, value == null ? "" : value, weight, false);
        }

        public static Cell strong(String label, String value, float weight) {
            return new Cell(label, value, weight, true);
        }
    }

    /** Riga di riquadri a tutta larghezza. */
    public void cells(float height, Cell... cells) throws IOException {
        room(height);
        float total = 0;
        for (Cell cell : cells) {
            total += cell.weight();
        }
        float x = MARGIN;
        for (Cell cell : cells) {
            float width = (RIGHT - MARGIN) * cell.weight() / total;
            box(x, width, height, false);
            put(cell.label(), x + PAD, y - LABEL - 2, REGULAR, LABEL);
            PDFont font = cell.strong() ? BOLD : REGULAR;
            float size = cell.strong() ? TEXT + 2 : TEXT;
            Fitted value = fit(cell.value(), width - 2 * PAD, font, size);
            put(value.text(), x + PAD, y - height + PAD + 1, font, value.size());
            x += width;
        }
        y -= height;
    }

    /** Titolo di una parte del documento, su fondo grigio. */
    public void band(String title) throws IOException {
        room(LINE);
        box(MARGIN, RIGHT - MARGIN, LINE, true);
        put(title, MARGIN + PAD, y - LINE + PAD, BOLD, SMALL);
        y -= LINE;
    }

    /**
     * Tabella con le colonne separate da righe verticali; la prima e' allineata a sinistra.
     *
     * @param weights larghezze in proporzione
     * @param minRows righe da lasciare comunque, anche vuote
     */
    public void grid(float[] weights, List<String> headers, List<List<String>> rows, int minRows) throws IOException {
        room(3 * LINE);
        gridRow(weights, headers, true);
        float top = y;
        for (List<String> row : rows) {
            if (y - LINE < BOTTOM) {
                frame(weights, top);
                newPage();
                gridRow(weights, headers, true);
                top = y;
            }
            gridRow(weights, row, false);
        }
        y = Math.max(BOTTOM, Math.min(y, top - minRows * LINE));
        frame(weights, top);
    }

    private void gridRow(float[] weights, List<String> values, boolean header) throws IOException {
        float x = MARGIN;
        PDFont font = header ? BOLD : REGULAR;
        for (int i = 0; i < weights.length; i++) {
            float width = columnWidth(weights, i);
            if (header) {
                box(x, width, LINE, true);
            }
            Fitted value = fit(values.get(i), width - 2 * PAD, font, SMALL);
            float left = i == 0 ? x + PAD : x + width - PAD - width(value.text(), font, value.size());
            put(value.text(), left, y - LINE + PAD, font, value.size());
            x += width;
        }
        y -= LINE;
    }

    /** Bordi delle colonne, da un punto della pagina fino a quello attuale. */
    private void frame(float[] weights, float top) throws IOException {
        float bottom = y;
        y = top;
        float x = MARGIN;
        for (int i = 0; i < weights.length; i++) {
            float width = columnWidth(weights, i);
            box(x, width, top - bottom, false);
            x += width;
        }
        y = bottom;
    }

    private static float columnWidth(float[] weights, int column) {
        float total = 0;
        for (float weight : weights) {
            total += weight;
        }
        return (RIGHT - MARGIN) * weights[column] / total;
    }

    /** Pagina nuova se l'altezza non ci sta. */
    private void room(float height) throws IOException {
        if (y - height < BOTTOM) {
            newPage();
        }
    }

    private void box(float x, float width, float height, boolean shaded) throws IOException {
        if (shaded) {
            page.setNonStrokingColor(SHADE);
            page.addRect(x, y - height, width, height);
            page.fill();
            page.setNonStrokingColor(0f);
        }
        page.setLineWidth(0.5f);
        page.addRect(x, y - height, width, height);
        page.stroke();
    }

    private record Fitted(String text, float size) {}

    /** Rimpicciolisce il testo finche' sta nella larghezza; se non basta lo taglia. */
    private static Fitted fit(String text, float maxWidth, PDFont font, float size) throws IOException {
        String clean = LatinText.clean(text);
        float smaller = size;
        while (smaller > LABEL && width(clean, font, smaller) > maxWidth) {
            smaller -= 0.5f;
        }
        while (clean.length() > 1 && width(clean, font, smaller) > maxWidth) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return new Fitted(clean, smaller);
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
        put(LatinText.clean(text), x, y, font, size);
    }

    private void put(String text, float x, float baseline, PDFont font, float size) throws IOException {
        page.beginText();
        page.setFont(font, size);
        page.newLineAtOffset(x, baseline);
        page.showText(LatinText.clean(text));
        page.endText();
    }

    private static float width(String text, PDFont font, float size) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }
}
