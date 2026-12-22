package it.orbita.payroll.util;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.dto.SlipLineResponse;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.entity.PayrollSettings;
import it.orbita.payroll.model.SlipKind;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.util.PdfSheet;
import it.orbita.shared.util.Slugs;

/** Cedolino in PDF. */
public final class SlipPdf {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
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

    /**
     * File da scaricare.
     *
     * @param official falso per i mesi di prova
     * @param closed falso se il mese e' ancora aperto
     */
    public static TableFile file(PayrollSettings.Company company, SlipResponse slip, boolean official, boolean closed) {
        String kind = slip.kind() == SlipKind.ORDINARY
                ? "cedolino"
                : slip.kind().label().toLowerCase(Locale.ITALIAN);
        return new TableFile(
                kind + "-" + FILE.format(slip.month()) + "-" + Slugs.of(slip.employeeName()) + ".pdf",
                "application/pdf",
                PdfSheet.write("cedolino", sheet -> render(sheet, company, slip, official, closed)));
    }

    static void render(
            PdfSheet sheet, PayrollSettings.Company company, SlipResponse slip, boolean official, boolean closed)
            throws IOException {
        SlipPdf pdf = new SlipPdf(sheet, slip);
        pdf.company(company);
        if (!official) {
            sheet.paragraph("Prova senza valore ufficiale: serve a confrontare i conti con le paghe attuali.", TEXT);
        } else if (!closed) {
            sheet.paragraph("Bozza: il mese non è ancora chiuso.", TEXT);
        }
        pdf.person();
        pdf.lines();
        pdf.totals();
    }

    private void company(PayrollSettings.Company company) throws IOException {
        sheet.leftBold(company.name() == null ? "" : company.name(), MARGIN, 13);
        sheet.rightBold(
                (slip.kind() == SlipKind.ORDINARY ? "Cedolino di " : slip.kind().label() + ", ")
                        + MONTH.format(slip.month()),
                RIGHT,
                13);
        String details = Stream.of(
                        company.address(),
                        labelled("Codice fiscale", company.taxCode()),
                        labelled("matricola INPS", company.inpsNumber()),
                        labelled("posizione INAIL", company.inailNumber()))
                .filter(Objects::nonNull)
                .collect(Collectors.joining(", "));
        if (!details.isEmpty()) {
            sheet.paragraph(details, TEXT);
        }
        sheet.space(1);
    }

    private static @Nullable String labelled(String label, @Nullable String value) {
        return value == null ? null : label + " " + value;
    }

    private void person() throws IOException {
        sheet.space(1);
        sheet.row();
        sheet.leftBold(slip.employeeName(), MARGIN, TEXT + 1);
        sheet.right(slip.taxCode() == null ? "" : "Codice fiscale " + slip.taxCode(), RIGHT);
        if (slip.jobTitle() != null) {
            pair("Mansione", slip.jobTitle());
        }
        pair("Assunzione", DATE.format(slip.hiredOn()));
        pair("Contratto", slip.agreementName() + ", livello " + slip.level());
        pair("Part-time", PdfSheet.number(slip.partTimePercent()) + "%");
        pair("Paga mensile e oraria", PdfSheet.amount(slip.monthlyPay()) + " e " + PdfSheet.amount(slip.hourlyPay()));
        if (slip.kind() == SlipKind.ORDINARY) {
            pair(
                    "Ore lavorate, ferie, permessi",
                    PdfSheet.number(slip.workedHours()) + ", " + PdfSheet.number(slip.vacationHours()) + ", "
                            + PdfSheet.number(slip.permitHours()));
        }
        sheet.space(1);
    }

    private void lines() throws IOException {
        sheet.row();
        sheet.leftBold("Voce", MARGIN, TEXT);
        sheet.rightBold("Quantità o base", QUANTITY, TEXT);
        sheet.rightBold("Valore", RATE, TEXT);
        sheet.rightBold("Importo", RIGHT, TEXT);
        sheet.rule();
        for (SlipLineResponse line : slip.lines()) {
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
