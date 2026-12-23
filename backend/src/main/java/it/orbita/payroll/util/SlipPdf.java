package it.orbita.payroll.util;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.dto.SlipDetails;
import it.orbita.payroll.dto.SlipLineResponse;
import it.orbita.payroll.dto.SlipPension;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.dto.SlipYear;
import it.orbita.payroll.entity.PayrollSettings;
import it.orbita.payroll.model.SlipKind;
import it.orbita.payroll.model.SlipSection;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.util.PdfSheet;
import it.orbita.shared.util.PdfSheet.Cell;
import it.orbita.shared.util.Slugs;
import it.orbita.workforce.dto.LeaveStatement;
import it.orbita.workforce.dto.SeniorityStatus;

/** Cedolino in PDF. */
public final class SlipPdf {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final float MARGIN = PdfSheet.MARGIN;
    private static final float RIGHT = PdfSheet.RIGHT;
    private static final float HEIGHT = 24;
    private static final float[] COLUMNS = {4.6f, 1.4f, 1.3f, 1.5f, 1.5f};
    private static final float[] LEAVE_COLUMNS = {3, 2, 2, 2, 2};

    /** Righe del corpo da lasciare comunque: tiene il piede alla stessa altezza in quasi tutti i cedolini. */
    private static final int BODY_ROWS = 17;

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
        pdf.title(official, closed);
        pdf.company(company);
        pdf.person();
        pdf.pay();
        pdf.lines();
        pdf.totals();
        pdf.pension();
        pdf.year();
        sheet.cells(HEIGHT + 8, Cell.of("Firma del datore di lavoro", null, 1), Cell.of("Firma per ricevuta", null, 1));
    }

    private void title(boolean official, boolean closed) throws IOException {
        sheet.row();
        sheet.leftBold("Prospetto di paga", MARGIN, 13);
        sheet.rightBold(
                (slip.kind() == SlipKind.ORDINARY ? "" : slip.kind().label() + ", ") + MONTH.format(slip.month()),
                RIGHT,
                13);
        if (!official) {
            sheet.paragraph(
                    "Prova senza valore ufficiale: serve a confrontare i conti con le paghe attuali.", PdfSheet.TEXT);
        } else if (!closed) {
            sheet.paragraph("Bozza: il mese non è ancora chiuso.", PdfSheet.TEXT);
        }
        sheet.rule();
        sheet.gap(6);
    }

    private void company(PayrollSettings.Company company) throws IOException {
        sheet.cells(
                HEIGHT,
                Cell.of("Azienda", company.name(), 3),
                Cell.of("Codice fiscale", company.taxCode(), 1.5f),
                Cell.of("Matricola INPS", company.inpsNumber(), 1.2f),
                Cell.of("Posizione INAIL", company.inailNumber(), 1.2f));
        sheet.cells(HEIGHT, Cell.of("Indirizzo", company.address(), 1));
        sheet.gap(6);
    }

    private void person() throws IOException {
        SlipDetails details = slip.details();
        sheet.cells(
                HEIGHT,
                Cell.strong("Cognome e nome", slip.employeeName(), 3),
                Cell.of("Codice fiscale", slip.taxCode(), 1.8f),
                Cell.of("Data di assunzione", DATE.format(slip.hiredOn()), 1.1f),
                Cell.of("Fine del rapporto", details == null ? null : date(details.endsOn()), 1.1f));
        sheet.cells(
                HEIGHT,
                Cell.of("Qualifica", slip.jobTitle(), 2),
                Cell.of("Contratto collettivo", slip.agreementName(), 2.6f),
                Cell.of("Livello", slip.level(), 0.8f),
                Cell.of("Orario", PdfSheet.number(slip.partTimePercent()) + "%", 0.8f));
    }

    /** Elementi della retribuzione, scatti di anzianita' e ore del mese. */
    private void pay() throws IOException {
        SlipDetails details = slip.details();
        if (details != null) {
            SeniorityStatus seniority = details.seniority();
            sheet.cells(
                    HEIGHT,
                    Cell.of("Paga base", PdfSheet.amount(details.basePay()), 1),
                    Cell.of("Scatti di anzianità", PdfSheet.amount(details.seniorityPay()), 1),
                    Cell.of("Superminimo", PdfSheet.amount(details.superminimum()), 1),
                    Cell.of("Retribuzione mensile", PdfSheet.amount(slip.monthlyPay()), 1),
                    Cell.of("Retribuzione oraria", PdfSheet.number(slip.hourlyPay()), 1));
            if (seniority != null) {
                sheet.cells(
                        HEIGHT,
                        Cell.of("Anzianità dal", DATE.format(seniority.since()), 1),
                        Cell.of("Scatti maturati", seniority.steps() + " di " + seniority.maxSteps(), 1),
                        Cell.of(
                                "Prossimo scatto",
                                seniority.nextOn() == null ? "Tutti maturati" : date(seniority.nextOn()),
                                1),
                        Cell.of("Importo di uno scatto", PdfSheet.amount(seniority.stepAmount()), 1));
            }
        }
        if (slip.kind() == SlipKind.ORDINARY) {
            sheet.cells(
                    HEIGHT,
                    Cell.of("Ore lavorate", PdfSheet.number(slip.workedHours()), 1),
                    Cell.of("Ore di ferie", PdfSheet.number(slip.vacationHours()), 1),
                    Cell.of("Ore di permesso", PdfSheet.number(slip.permitHours()), 1),
                    Cell.of("Giorni di detrazione", details == null ? null : String.valueOf(details.taxDays()), 1));
        }
        sheet.gap(6);
    }

    private void lines() throws IOException {
        List<List<String>> rows = slip.lines().stream()
                .map(line -> {
                    boolean withheld = withheld(line);
                    return List.of(
                            line.label(),
                            line.quantity() == null ? "" : PdfSheet.number(line.quantity()),
                            line.rate() == null ? "" : PdfSheet.number(line.rate()),
                            withheld ? PdfSheet.amount(line.amount().negate()) : "",
                            withheld ? "" : PdfSheet.amount(line.amount()));
                })
                .toList();
        sheet.grid(
                COLUMNS, List.of("Voce", "Ore, giorni o base", "Valore", "Trattenute", "Competenze"), rows, BODY_ROWS);
    }

    /** Contributi e imposte stanno fra le trattenute, con le detrazioni in meno; il resto secondo il segno. */
    private static boolean withheld(SlipLineResponse line) {
        return line.section() == SlipSection.CONTRIBUTIONS
                || line.section() == SlipSection.TAXES
                || line.amount().signum() < 0;
    }

    private void totals() throws IOException {
        SlipTotals t = slip.totals();
        BigDecimal withheld = slip.lines().stream()
                .filter(SlipPdf::withheld)
                .map(line -> line.amount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        sheet.cells(
                HEIGHT + 4,
                Cell.of("Totale lordo", PdfSheet.amount(t.gross()), 1),
                Cell.of("Totale trattenute", PdfSheet.amount(withheld), 1),
                Cell.of("Totale competenze", PdfSheet.amount(t.net().add(withheld)), 1),
                Cell.strong("Netto in busta, euro", PdfSheet.amount(t.net()), 1.4f));
        sheet.cells(
                HEIGHT,
                Cell.of("Imponibile INPS", PdfSheet.amount(t.contributionBase()), 1),
                Cell.of("Contributi", PdfSheet.amount(t.contributions()), 1),
                Cell.of("Imponibile IRPEF", PdfSheet.amount(t.taxable()), 1),
                Cell.of("IRPEF trattenuta", PdfSheet.amount(t.netTax()), 1),
                Cell.of("TFR del mese", PdfSheet.amount(t.severance()), 1));
        sheet.gap(6);
    }

    /** Dove va il TFR: al fondo pensione, con i contributi, o in azienda. */
    private void pension() throws IOException {
        SlipPension pension = slip.pension();
        if (pension == null) {
            return;
        }
        sheet.band("Previdenza complementare, " + pension.fundName());
        sheet.cells(
                HEIGHT,
                Cell.of("Iscrizione dal", DATE.format(pension.since()), 1),
                Cell.of("Retribuzione di calcolo", PdfSheet.amount(pension.base()), 1),
                Cell.of(percent("Dipendente", pension.employeePercent()), PdfSheet.amount(pension.employee()), 1),
                Cell.of(percent("Azienda", pension.companyPercent()), PdfSheet.amount(pension.company()), 1),
                Cell.of("TFR al fondo", PdfSheet.amount(pension.severance()), 1));
        sheet.gap(6);
    }

    private static String percent(String label, BigDecimal percent) {
        return label + ", " + PdfSheet.number(percent) + "%";
    }

    /** Ferie, permessi e progressivi dell'anno. */
    private void year() throws IOException {
        SlipDetails details = slip.details();
        if (details == null) {
            return;
        }
        List<List<String>> leave = new ArrayList<>();
        leave(leave, "Ferie", details.vacation());
        leave(leave, "Permessi", details.permits());
        if (!leave.isEmpty()) {
            sheet.grid(
                    LEAVE_COLUMNS,
                    List.of("Ore a fine mese", "Residuo anni prec.", "Maturato", "Goduto", "Residuo"),
                    leave,
                    0);
            sheet.gap(6);
        }
        SlipYear year = details.year();
        sheet.band("Progressivi dell'anno " + slip.month().getYear());
        sheet.cells(
                HEIGHT,
                Cell.of("Imponibile INPS", PdfSheet.amount(year.contributionBase()), 1),
                Cell.of("Imponibile IRPEF", PdfSheet.amount(year.taxable()), 1),
                Cell.of("IRPEF trattenuta", PdfSheet.amount(year.taxPaid()), 1),
                Cell.of("TFR dell'anno in azienda", PdfSheet.amount(year.severance()), 1),
                Cell.of("TFR degli anni precedenti", PdfSheet.amount(year.severanceFund()), 1));
        if (slip.pension() != null) {
            sheet.cells(
                    HEIGHT,
                    Cell.of("Contributi al fondo pensione", PdfSheet.amount(year.pension()), 1),
                    Cell.of("TFR al fondo pensione", PdfSheet.amount(year.pensionSeverance()), 1));
        }
        sheet.gap(6);
    }

    private static void leave(List<List<String>> rows, String label, @Nullable LeaveStatement statement) {
        if (statement != null) {
            rows.add(List.of(
                    label,
                    PdfSheet.number(statement.previous()),
                    PdfSheet.number(statement.accrued()),
                    PdfSheet.number(statement.taken()),
                    PdfSheet.number(statement.left())));
        }
    }

    private static @Nullable String date(@Nullable LocalDate day) {
        return day == null ? null : DATE.format(day);
    }
}
