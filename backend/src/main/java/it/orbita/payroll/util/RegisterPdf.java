package it.orbita.payroll.util;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import it.orbita.payroll.entity.PayrollSettings;
import it.orbita.shared.util.PdfSheet;
import it.orbita.workforce.dto.AttendanceDay;
import it.orbita.workforce.model.LeaveType;

/** Libro unico del lavoro di un mese: cedolini e presenze, con i fogli numerati. */
public final class RegisterPdf {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d", Locale.ITALIAN);
    private static final float DATE = PdfSheet.MARGIN;
    private static final float WORKED = 170;
    private static final float EXTRA = 250;
    private static final float ABSENT = 330;
    private static final float REASON = 345;

    private RegisterPdf() {}

    /** @param pages fogli del documento */
    public record Printed(byte[] pdf, int pages) {}

    /** @param firstSheet numero del primo foglio; zero per un mese di prova, senza numeri */
    public static Printed write(
            PayrollSettings.Company company, LocalDate month, List<SlipSnapshot> slips, int firstSheet) {
        AtomicInteger pages = new AtomicInteger();
        byte[] pdf = PdfSheet.write("libro unico", sheet -> {
            sheet.footer(page -> {
                pages.set(page);
                String authorization =
                        company.inailAuthorization() == null ? "" : ", aut. INAIL " + company.inailAuthorization();
                return firstSheet == 0
                        ? "Prova senza valore ufficiale, " + MONTH.format(month)
                        : "Libro unico del lavoro, " + MONTH.format(month) + ", foglio " + (firstSheet + page - 1)
                                + authorization;
            });
            boolean first = true;
            for (SlipSnapshot snapshot : slips) {
                if (!first) {
                    sheet.newPage();
                }
                first = false;
                SlipPdf.render(sheet, company, snapshot.slip(), firstSheet > 0, true);
                if (!snapshot.days().isEmpty()) {
                    sheet.newPage();
                    calendar(sheet, snapshot);
                }
            }
        });
        return new Printed(pdf, pages.get());
    }

    private static void calendar(PdfSheet sheet, SlipSnapshot snapshot) throws IOException {
        sheet.leftBold(
                "Presenze di " + snapshot.slip().employeeName() + ", "
                        + MONTH.format(snapshot.slip().month()),
                PdfSheet.MARGIN,
                PdfSheet.TEXT + 2);
        sheet.space(1);
        sheet.row();
        sheet.leftBold("Giorno", DATE, PdfSheet.TEXT);
        sheet.rightBold("Lavorate", WORKED, PdfSheet.TEXT);
        sheet.rightBold("Oltre l'orario", EXTRA, PdfSheet.TEXT);
        sheet.rightBold("Assenza", ABSENT, PdfSheet.TEXT);
        sheet.leftBold("Motivo", REASON, PdfSheet.TEXT);
        sheet.rule();
        for (AttendanceDay day : snapshot.days()) {
            sheet.row();
            sheet.left(DAY.format(day.day()), DATE);
            hours(sheet, day.worked(), WORKED);
            hours(sheet, day.extra(), EXTRA);
            hours(sheet, day.absent(), ABSENT);
            sheet.left(reason(day), REASON);
        }
    }

    private static void hours(PdfSheet sheet, BigDecimal value, float right) throws IOException {
        if (value.signum() > 0) {
            sheet.right(PdfSheet.number(value), right);
        }
    }

    private static String reason(AttendanceDay day) {
        if (!day.employed()) {
            return "Fuori contratto";
        }
        if (day.holiday() != null) {
            return day.holiday();
        }
        String absences = day.absences().keySet().stream().map(LeaveType::label).collect(Collectors.joining(", "));
        return absences.isEmpty() && day.expected().signum() == 0 ? "Riposo" : absences;
    }
}
