package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.LocalDuesRepository;
import it.orbita.payroll.dao.PayEntryRepository;
import it.orbita.payroll.dao.PayProfileRepository;
import it.orbita.payroll.dto.PayEntryResponse;
import it.orbita.payroll.dto.SlipLineResponse;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.entity.AgreementRules;
import it.orbita.payroll.entity.LocalDues;
import it.orbita.payroll.entity.PayEntry;
import it.orbita.payroll.entity.PayItem;
import it.orbita.payroll.entity.PayProfile;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.model.AgreementRule;
import it.orbita.payroll.model.PayItemKind;
import it.orbita.payroll.model.SlipSection;
import it.orbita.payroll.model.TaxRule;
import it.orbita.payroll.util.MonthPay;
import it.orbita.payroll.util.SlipCalculator;
import it.orbita.payroll.util.TaxTables;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.PdfSheet;
import it.orbita.workforce.dto.Attendance;
import it.orbita.workforce.dto.AttendanceDay;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.PayTerms;
import it.orbita.workforce.model.AttendanceOrigin;
import it.orbita.workforce.model.LeaveType;
import it.orbita.workforce.service.AttendanceService;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.PayService;

/** Raccoglie contratti, presenze, voci e regole di un mese e calcola i cedolini. */
@Service
@Transactional(readOnly = true)
class SlipEngineServiceImpl {

    /** Rate delle addizionali: i saldi da gennaio a novembre, l'acconto comunale da marzo a novembre. */
    private static final int BALANCE_INSTALLMENTS = 11;

    private static final int ADVANCE_INSTALLMENTS = 9;

    private final AttendanceService attendances;
    private final PayService pay;
    private final EmployeeService employees;
    private final PayrollRulesServiceImpl rules;
    private final PayEntryRepository entries;
    private final PayProfileRepository profiles;
    private final LocalDuesRepository dues;

    SlipEngineServiceImpl(
            AttendanceService attendances,
            PayService pay,
            EmployeeService employees,
            PayrollRulesServiceImpl rules,
            PayEntryRepository entries,
            PayProfileRepository profiles,
            LocalDuesRepository dues) {
        this.attendances = attendances;
        this.pay = pay;
        this.employees = employees;
        this.rules = rules;
        this.entries = entries;
        this.profiles = profiles;
        this.dues = dues;
    }

    /** Dati comuni a tutti i cedolini di un mese. */
    private record Month(
            LocalDate first,
            TaxRules taxRules,
            Map<UUID, List<PayTerms>> terms,
            Map<UUID, List<PayEntry>> entries,
            Map<UUID, PayProfile> profiles,
            Map<UUID, LocalDues> dues,
            BigDecimal companyPercent) {}

    String requireEmployee(UUID employeeId) {
        return employees.directory().stream()
                .filter(person -> person.id().equals(employeeId))
                .map(EmployeeSummary::name)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Persona", employeeId));
    }

    List<SlipResponse> month(LocalDate day) {
        LocalDate first = day.withDayOfMonth(1);
        Month month = new Month(
                first,
                rules.taxRules(first),
                pay.terms(),
                entries.ofMonth(first).stream().collect(Collectors.groupingBy(PayEntry::getEmployeeId)),
                profiles.findAll().stream().collect(Collectors.toMap(PayProfile::getEmployeeId, Function.identity())),
                dues.findByYear(first.getYear()).stream()
                        .collect(Collectors.toMap(LocalDues::getEmployeeId, Function.identity())),
                pay.settings().contributionPercent());
        return attendances.month(first).stream()
                .filter(attendance -> month.terms().containsKey(attendance.employeeId()))
                .map(attendance -> slip(month, attendance))
                .toList();
    }

    private SlipResponse slip(Month month, Attendance attendance) {
        UUID person = attendance.employeeId();
        List<PayTerms> all = month.terms().get(person);
        MonthPay pay = new MonthPay(
                YearMonth.from(month.first()),
                all.stream()
                        .filter(terms -> terms.overlaps(
                                month.first(), month.first().plusMonths(1).minusDays(1)))
                        .toList());
        PayTerms current = pay.current();
        BigDecimal hourly = MonthPay.hourly(current);
        List<PayEntry> added = month.entries().getOrDefault(person, List.of());
        List<SlipCalculator.Line> earnings = new ArrayList<>(pay.lines());
        BigDecimal unpaid = attendance.absent(LeaveType.UNPAID);
        if (unpaid.signum() > 0) {
            earnings.add(SlipCalculator.Line.pay(
                    "Assenza non retribuita, ore",
                    unpaid,
                    hourly,
                    cents(unpaid.multiply(hourly)).negate()));
        }
        added.forEach(entry -> earnings.add(toLine(entry, hourly)));

        AgreementRules agreement = rules.agreementRules(current.agreementId());
        SlipCalculator.Shares shares = shares(agreement, month.companyPercent());
        PayProfile profile = month.profiles().getOrDefault(person, new PayProfile(person));
        BigDecimal fullYear = MonthPay.monthly(current)
                .multiply(BigDecimal.valueOf(current.monthsPerYear()))
                .multiply(BigDecimal.ONE.subtract(shares.employee().movePointLeft(2)));
        BigDecimal thisYear = fullYear.multiply(MonthPay.yearShare(month.first().getYear(), all));
        TaxTables tables = new TaxTables(month.taxRules());
        SlipCalculator.Slip slip = SlipCalculator.calculate(
                tables,
                earnings,
                new SlipCalculator.Person(
                        pay.days(),
                        thisYear,
                        fullYear,
                        profile.getOtherIncome(),
                        profile.getOtherDeductions(),
                        profile.isBonuses()),
                shares,
                local(month.dues().get(person), month.first().getMonthValue()));
        return new SlipResponse(
                person,
                attendance.name(),
                attendance.taxCode(),
                month.first(),
                current.agreementName(),
                current.level(),
                current.partTimePercent(),
                MonthPay.monthly(current),
                hourly,
                attendance.total(AttendanceDay::worked),
                attendance.absent(LeaveType.VACATION),
                attendance.absent(LeaveType.PERMIT),
                slip.lines().stream().map(SlipEngineServiceImpl::toResponse).toList(),
                slip.totals(),
                added.stream().map(SlipEngineServiceImpl::toResponse).toList(),
                warnings(month, attendance, slip.totals(), tables));
    }

    private static SlipCalculator.Shares shares(AgreementRules rules, BigDecimal usual) {
        BigDecimal company = rules.amount(AgreementRule.COMPANY_PERCENT);
        return new SlipCalculator.Shares(
                rules.amount(AgreementRule.EMPLOYEE_PERCENT),
                company.signum() == 0 ? usual : company,
                rules.amount(AgreementRule.ACCIDENT_PERCENT));
    }

    private static List<String> warnings(Month month, Attendance attendance, SlipTotals totals, TaxTables tables) {
        List<String> warnings = new ArrayList<>();
        if (month.taxRules().getValidFrom().getYear() < month.first().getYear()) {
            warnings.add("Le regole usate sono quelle del "
                    + month.taxRules().getValidFrom().getYear() + ": controlla se per il "
                    + month.first().getYear() + " sono cambiate");
        }
        if (attendance.origin() == AttendanceOrigin.WAITING) {
            warnings.add("Le ore del mese non sono ancora approvate: vale il calendario");
        }
        BigDecimal missing = attendance.total(AttendanceDay::missing);
        if (attendance.origin() == AttendanceOrigin.APPROVED && missing.signum() > 0) {
            warnings.add("Ore previste e non giustificate, pagate lo stesso: " + PdfSheet.number(missing));
        }
        BigDecimal extra = attendance.total(AttendanceDay::extra);
        if (extra.signum() > 0) {
            warnings.add("Ore oltre l'orario da valutare come straordinario: " + PdfSheet.number(extra));
        }
        if (attendance.absent(LeaveType.SICKNESS).signum() > 0) {
            warnings.add("La malattia è pagata come lavoro: l'indennità dell'INPS non è ancora calcolata");
        }
        BigDecimal days = BigDecimal.valueOf(attendance.days().stream()
                .filter(day -> day.employed() && day.expected().signum() > 0)
                .count());
        if (totals.contributionBase().compareTo(days.multiply(tables.amount(TaxRule.DAILY_MINIMUM))) < 0) {
            warnings.add("L'imponibile dei contributi è sotto il minimale: va verificato");
        }
        if (totals.net().signum() < 0) {
            warnings.add("Il netto è negativo");
        }
        return warnings;
    }

    private static SlipCalculator.Local local(@Nullable LocalDues due, int month) {
        if (due == null) {
            return new SlipCalculator.Local(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        int advance = month - (BALANCE_INSTALLMENTS - ADVANCE_INSTALLMENTS);
        return new SlipCalculator.Local(
                installment(due.getRegion(), month, BALANCE_INSTALLMENTS),
                installment(due.getTown(), month, BALANCE_INSTALLMENTS),
                installment(due.getTownAdvance(), advance, ADVANCE_INSTALLMENTS));
    }

    /** Rata numero {@code n}: la somma di tutte fa sempre il totale, senza centesimi persi. */
    private static BigDecimal installment(BigDecimal total, int n, int count) {
        return n < 1 || n > count ? BigDecimal.ZERO : until(total, n, count).subtract(until(total, n - 1, count));
    }

    private static BigDecimal until(BigDecimal total, int n, int count) {
        return total.multiply(BigDecimal.valueOf(n)).divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    private static SlipCalculator.Line toLine(PayEntry entry, BigDecimal hourly) {
        PayItem item = entry.getItem();
        String label = entry.getNote() == null ? item.getName() : item.getName() + " (" + entry.getNote() + ")";
        BigDecimal quantity = entry.getQuantity();
        BigDecimal rate = null;
        BigDecimal amount = entry.getAmount();
        if (quantity != null) {
            rate = hourly.multiply(item.getHourlyPercent()).movePointLeft(2).setScale(5, RoundingMode.HALF_UP);
            amount = cents(quantity.multiply(rate));
        }
        boolean earning = item.getKind() == PayItemKind.EARNING;
        return new SlipCalculator.Line(
                earning && (item.isContributed() || item.isTaxed()) ? SlipSection.EARNINGS : SlipSection.OTHER,
                label,
                quantity,
                rate,
                earning ? amount : amount.negate(),
                item.isContributed(),
                item.isTaxed(),
                item.isSeverance());
    }

    private static SlipLineResponse toResponse(SlipCalculator.Line line) {
        return new SlipLineResponse(line.section(), line.label(), line.quantity(), line.rate(), line.amount());
    }

    private static PayEntryResponse toResponse(PayEntry entry) {
        return new PayEntryResponse(
                entry.getId(),
                entry.getItem().getId(),
                entry.getItem().getName(),
                entry.getNote(),
                entry.getQuantity(),
                entry.getAmount());
    }

    private static BigDecimal cents(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
