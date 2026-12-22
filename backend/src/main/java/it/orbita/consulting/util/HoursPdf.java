package it.orbita.consulting.util;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.entity.ConfirmedHours;
import it.orbita.consulting.entity.HoursConfirmation;
import it.orbita.shared.util.PdfSheet;

/** Ore di un mese in PDF, da allegare alla richiesta di conferma. Non contiene tariffe. */
public final class HoursPdf {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE dd/MM", Locale.ITALIAN);
    private static final float PERSON = 110;
    private static final float WORK = 250;

    private final PdfSheet sheet;

    private HoursPdf(PdfSheet sheet) {
        this.sheet = sheet;
    }

    /** Nomi e testi che non stanno nella richiesta. */
    public record Header(String companyName, @Nullable String letterhead, String clientName, String project) {}

    public static byte[] write(HoursConfirmation confirmation, Header header) {
        return PdfSheet.write("ore di " + header.project(), sheet -> new HoursPdf(sheet).render(confirmation, header));
    }

    private void render(HoursConfirmation confirmation, Header header) throws IOException {
        sheet.leftBold(header.companyName(), PdfSheet.MARGIN, 13);
        sheet.rightBold("Ore di " + MONTH.format(confirmation.getMonth()), PdfSheet.RIGHT, 13);
        if (header.letterhead() != null) {
            for (String line : header.letterhead().split("\\R")) {
                sheet.paragraph(line, PdfSheet.TEXT);
            }
        }
        sheet.space(1);
        sheet.row();
        sheet.left("Cliente: " + header.clientName(), PdfSheet.MARGIN);
        sheet.row();
        sheet.left("Commessa: " + header.project(), PdfSheet.MARGIN);
        sheet.space(1);
        tableHeader();
        for (ConfirmedHours row : confirmation.getRows()) {
            List<String> work = sheet.wrap(row.getDescription(), PdfSheet.RIGHT - WORK - 50, PdfSheet.TEXT);
            if (!sheet.fits(work.size())) {
                sheet.newPage();
                tableHeader();
            }
            sheet.row();
            sheet.left(DAY.format(row.getDay()), PdfSheet.MARGIN);
            sheet.left(row.getEmployeeName() == null ? "" : row.getEmployeeName(), PERSON);
            sheet.left(work.getFirst(), WORK);
            sheet.right(PdfSheet.number(row.getHours()), PdfSheet.RIGHT);
            for (String rest : work.subList(1, work.size())) {
                sheet.row();
                sheet.left(rest, WORK);
            }
        }
        sheet.rule();
        sheet.row();
        sheet.rightBold("Totale " + PdfSheet.number(confirmation.total()) + " ore", PdfSheet.RIGHT, PdfSheet.TEXT + 1);
    }

    private void tableHeader() throws IOException {
        sheet.row();
        sheet.leftBold("Giorno", PdfSheet.MARGIN, PdfSheet.TEXT);
        sheet.leftBold("Persona", PERSON, PdfSheet.TEXT);
        sheet.leftBold("Attività", WORK, PdfSheet.TEXT);
        sheet.rightBold("Ore", PdfSheet.RIGHT, PdfSheet.TEXT);
        sheet.rule();
    }
}
