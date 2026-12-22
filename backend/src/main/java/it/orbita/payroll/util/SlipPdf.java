package it.orbita.payroll.util;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import it.orbita.payroll.dto.SlipLineResponse;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.model.SlipKind;
import it.orbita.shared.util.PdfSheet;

/** Cedolino in PDF. */
public final class SlipPdf {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final float MARGIN = PdfSheet.MARGIN;
    private static final float RIGHT = PdfSheet.RIGHT;
    private static final float TEXT = PdfSheet.TEXT;
    private static final float QUANTITY = 380;
    private static final float RATE = 460;

    private final PdfSheet sheet;
    private final SlipResponse slip;

    private SlipPdf(PdfSheet sheet, SlipResponse slip) {
        this.sheet = sheet;
        this.slip = slip;
    }

    public static byte[] write(String company, SlipResponse slip) {
        return PdfSheet.write("cedolino", sheet -> new SlipPdf(sheet, slip).render(company));
    }

    private void render(String company) throws IOException {
        sheet.leftBold(company, MARGIN, 13);
        sheet.rightBold(
                slip.kind() == SlipKind.ORDINARY
                        ? "Cedolino di " + MONTH.format(slip.month())
                        : slip.kind().label() + ", " + MONTH.format(slip.month()),
                RIGHT,
                13);
        sheet.space(1);
        sheet.paragraph("Prova senza valore ufficiale: serve a confrontare i conti con le paghe attuali.", TEXT);
        sheet.space(1);
        sheet.row();
        sheet.leftBold(slip.employeeName(), MARGIN, TEXT + 1);
        sheet.right(slip.taxCode() == null ? "" : "Codice fiscale " + slip.taxCode(), RIGHT);
        pair("Contratto", slip.agreementName() + ", livello " + slip.level());
        pair("Part-time", PdfSheet.number(slip.partTimePercent()) + "%");
        pair("Paga mensile e oraria", PdfSheet.amount(slip.monthlyPay()) + " e " + PdfSheet.amount(slip.hourlyPay()));
        pair(
                "Ore lavorate, ferie, permessi",
                PdfSheet.number(slip.workedHours()) + ", " + PdfSheet.number(slip.vacationHours()) + ", "
                        + PdfSheet.number(slip.permitHours()));
        sheet.space(1);
        lines();
        totals();
    }

    private void lines() throws IOException {
        sheet.row();
        sheet.leftBold("Voce", MARGIN, TEXT);
        sheet.rightBold("Quantità o base", QUANTITY, TEXT);
        sheet.rightBold("Valore", RATE, TEXT);
        sheet.rightBold("Importo", RIGHT, TEXT);
        sheet.rule();
        for (SlipLineResponse line : slip.lines()) {
            if (!sheet.fits(1)) {
                sheet.newPage();
            }
            sheet.row();
            sheet.left(sheet.wrap(line.label(), QUANTITY - MARGIN - 70, TEXT).getFirst(), MARGIN);
            if (line.quantity() != null) {
                sheet.right(PdfSheet.number(line.quantity()), QUANTITY);
            }
            if (line.rate() != null) {
                sheet.right(PdfSheet.number(line.rate()), RATE);
            }
            sheet.right(PdfSheet.amount(line.amount()), RIGHT);
        }
        sheet.rule();
    }

    private void totals() throws IOException {
        if (!sheet.fits(8)) {
            sheet.newPage();
        }
        SlipTotals t = slip.totals();
        pair("Totale lordo", PdfSheet.amount(t.gross()));
        pair("Imponibile dei contributi", PdfSheet.amount(t.contributionBase()));
        pair("Imponibile IRPEF", PdfSheet.amount(t.taxable()));
        pair("IRPEF trattenuta", PdfSheet.amount(t.netTax()));
        pair("TFR maturato nel mese", PdfSheet.amount(t.severance()));
        sheet.space(1);
        sheet.row();
        sheet.rightBold("Netto in busta EUR", RATE, TEXT + 3);
        sheet.rightBold(PdfSheet.amount(t.net()), RIGHT, TEXT + 3);
    }

    private void pair(String label, String value) throws IOException {
        sheet.row();
        sheet.left(label, MARGIN);
        sheet.right(value, RIGHT);
    }
}
