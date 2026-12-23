package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dto.LocalDuesDto;
import it.orbita.payroll.dto.SlipDetails;
import it.orbita.payroll.dto.SlipPension;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipYear;
import it.orbita.payroll.entity.AgreementRules;
import it.orbita.payroll.entity.LocalTax;
import it.orbita.payroll.entity.PayProfile;
import it.orbita.payroll.entity.PensionChoice;
import it.orbita.payroll.entity.PensionFund;
import it.orbita.payroll.entity.YearOpening;
import it.orbita.payroll.model.AgreementRule;
import it.orbita.payroll.model.LocalTaxKind;
import it.orbita.payroll.model.PensionBase;
import it.orbita.payroll.model.SlipKind;
import it.orbita.payroll.model.SlipSection;
import it.orbita.payroll.service.impl.SlipDataServiceImpl.MonthData;
import it.orbita.payroll.util.AbsencePay;
import it.orbita.payroll.util.ExtraMonths;
import it.orbita.payroll.util.LocalTaxes;
import it.orbita.payroll.util.MonthPay;
import it.orbita.payroll.util.SeverancePay;
import it.orbita.payroll.util.SlipCalculator;
import it.orbita.payroll.util.SlipLines;
import it.orbita.payroll.util.SlipSnapshot;
import it.orbita.payroll.util.SlipWarnings;
import it.orbita.payroll.util.TaxTables;
import it.orbita.payroll.util.YearPosition;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.workforce.dto.Attendance;
import it.orbita.workforce.dto.AttendanceDay;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.LeaveStatements;
import it.orbita.workforce.dto.PayTerms;
import it.orbita.workforce.model.LeaveType;
import it.orbita.workforce.service.AbsenceService;
import it.orbita.workforce.service.EmployeeService;

/** Calcola i cedolini di un mese: mensilita', mensilita' aggiuntive, conguaglio e fine rapporto. */
@Service
@Transactional(readOnly = true)
class SlipEngineServiceImpl {

    private static final int DECEMBER = 12;

    private final SlipDataServiceImpl data;
    private final AbsenceService absences;
    private final EmployeeService employees;
    private final ClosedSlipServiceImpl closed;

    SlipEngineServiceImpl(
            SlipDataServiceImpl data,
            AbsenceService absences,
            EmployeeService employees,
            ClosedSlipServiceImpl closed) {
        this.data = data;
        this.absences = absences;
        this.employees = employees;
        this.closed = closed;
    }

    /**
     * Una persona in un mese.
     *
     * @param leaving vero se il suo ultimo contratto finisce in questo mese
     */
    private record Case(
            MonthData month,
            Attendance attendance,
            List<PayTerms> contracts,
            MonthPay pay,
            AgreementRules rules,
            TaxTables tables,
            boolean leaving) {

        UUID id() {
            return attendance.employeeId();
        }

        PayTerms current() {
            return pay.current();
        }

        BigDecimal hourly() {
            return MonthPay.hourly(pay.current());
        }
    }

    String requireEmployee(UUID employeeId) {
        return employees.directory().stream()
                .filter(person -> person.id().equals(employeeId))
                .map(EmployeeSummary::name)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Persona", employeeId));
    }

    /** Cedolini di un mese: quelli chiusi com'erano, gli altri calcolati adesso, senza i dati del prospetto. */
    List<SlipSnapshot> snapshots(LocalDate month) {
        return closed.of(month).orElseGet(() -> compute(month));
    }

    /** Come {@link #snapshots}, con i dati del prospetto per le persone scelte: servono i conti di tutto l'anno. */
    List<SlipSnapshot> complete(LocalDate month, Predicate<UUID> people) {
        return closed.of(month).orElseGet(() -> compute(month, people));
    }

    /** Calcola con i dati di adesso, anche se il mese e' chiuso. */
    List<SlipSnapshot> compute(LocalDate day) {
        return compute(day, person -> false);
    }

    private List<SlipSnapshot> compute(LocalDate day, Predicate<UUID> complete) {
        MonthData month = data.load(YearMonth.from(day));
        List<Case> cases = cases(month);
        Set<UUID> settled = cases.stream()
                .filter(person -> person.leaving() || month.month().getMonthValue() == DECEMBER)
                .map(Case::id)
                .collect(Collectors.toSet());
        Set<UUID> detailed = cases.stream().map(Case::id).filter(complete).collect(Collectors.toSet());
        Set<UUID> needed = new HashSet<>(settled);
        needed.addAll(detailed);
        Map<UUID, YearPosition> past = yearBefore(month, needed);
        return cases.stream()
                .flatMap(person -> {
                    YearPosition before = past.get(person.id());
                    List<SlipSnapshot> slips = slips(person, settled.contains(person.id()) ? before : null);
                    return (detailed.contains(person.id()) ? detailed(person, slips, before) : slips).stream();
                })
                .toList();
    }

    /** Aggiunge i dati del prospetto. Il cedolino del mese e' il primo, ma nei progressivi conta per ultimo. */
    private List<SlipSnapshot> detailed(Case person, List<SlipSnapshot> slips, YearPosition before) {
        PayTerms terms = person.current();
        LocalDate first = person.month().month().atDay(1);
        LeaveStatements leave =
                absences.statements(person.id(), person.month().month().atEndOfMonth());
        BigDecimal seniorityPay = MonthPay.share(terms.seniorityPay(), terms);
        BigDecimal superminimum = MonthPay.share(terms.superminimum(), terms);
        YearPosition total = slips.stream().map(SlipSnapshot::position).reduce(before, YearPosition::plus);
        YearPosition running = before;
        List<SlipSnapshot> result = new ArrayList<>();
        for (SlipSnapshot snapshot : slips) {
            boolean ordinary = snapshot.slip().kind() == SlipKind.ORDINARY;
            running = ordinary ? running : running.plus(snapshot.position());
            YearPosition year = ordinary ? total : running;
            SlipDetails details = new SlipDetails(
                    terms.endsOn(),
                    MonthPay.monthly(terms).subtract(seniorityPay).subtract(superminimum),
                    seniorityPay,
                    superminimum,
                    ordinary ? person.pay().days() : 0,
                    terms.seniority() == null ? null : terms.seniority().on(first, terms.partTimePercent()),
                    leave.vacation(),
                    leave.permits(),
                    new SlipYear(
                            year.contributionBase(),
                            year.taxable(),
                            year.taxPaid(),
                            year.severance(),
                            person.month().openingOf(person.id()).getSeveranceFund(),
                            year.pension(),
                            year.pensionSeverance()));
            result.add(new SlipSnapshot(snapshot.slip().with(details), snapshot.position(), snapshot.days()));
        }
        return result;
    }

    private List<Case> cases(MonthData month) {
        TaxTables tables = new TaxTables(month.taxRules());
        return month.people().stream()
                .map(attendance -> {
                    List<PayTerms> all = month.terms().get(attendance.employeeId());
                    MonthPay pay = new MonthPay(month.month(), MonthPay.during(month.month(), all));
                    LocalDate end = all.getLast().endsOn();
                    return new Case(
                            month,
                            attendance,
                            all,
                            pay,
                            data.agreementRules(pay.current()),
                            tables,
                            end != null && YearMonth.from(end).equals(month.month()));
                })
                .toList();
    }

    /** Conti dei mesi prima, nello stesso anno, per chi fa il conguaglio. */
    private Map<UUID, YearPosition> yearBefore(MonthData month, Set<UUID> people) {
        Map<UUID, YearPosition> result = new HashMap<>();
        people.forEach(id -> result.put(id, month.openingOf(id).position()));
        for (int m = 1; m < month.month().getMonthValue() && !people.isEmpty(); m++) {
            int number = m;
            YearMonth earlier = month.month().withMonth(m);
            closed
                    .of(earlier.atDay(1))
                    .orElseGet(() -> cases(data.load(earlier)).stream()
                            .filter(person -> people.contains(person.id()))
                            .flatMap(person -> slips(person, null).stream())
                            .toList())
                    .stream()
                    .filter(slip -> people.contains(slip.slip().employeeId())
                            && month.openingOf(slip.slip().employeeId()).getFromMonth() <= number)
                    .forEach(slip -> result.merge(slip.slip().employeeId(), slip.position(), YearPosition::plus));
        }
        return result;
    }

    /** Il cedolino del mese, e quelli di tredicesima e quattordicesima quando si pagano. */
    private List<SlipSnapshot> slips(Case person, @Nullable YearPosition past) {
        List<SlipSnapshot> result = new ArrayList<>();
        YearPosition before = past;
        for (SlipKind kind : List.of(SlipKind.THIRTEENTH, SlipKind.FOURTEENTH)) {
            if (ExtraMonths.payMonth(kind, person.rules(), person.current())
                    != person.month().month().getMonthValue()) {
                continue;
            }
            Optional<SlipCalculator.Line> line =
                    ExtraMonths.paid(kind, person.month().month(), person.contracts());
            if (line.isPresent()) {
                SlipSnapshot extra = extra(person, kind, line.get());
                result.add(extra);
                before = before == null ? null : before.plus(extra.position());
            }
        }
        result.addFirst(before == null ? ordinary(person) : settled(person, before));
        return result;
    }

    private SlipSnapshot extra(Case person, SlipKind kind, SlipCalculator.Line line) {
        SlipCalculator.Slip slip = SlipCalculator.calculate(
                List.of(line), situation(person, 0, SlipCalculator.Local.NONE, extraBase(person, line), null));
        return new SlipSnapshot(
                response(person, kind, slip, null, null, new SlipWarnings()), slip.position(), List.of());
    }

    private SlipSnapshot ordinary(Case person) {
        SlipCalculator.Slip slip = SlipCalculator.calculate(
                earnings(person),
                situation(
                        person,
                        person.pay().days(),
                        LocalTaxes.installments(
                                person.month().duesOf(person.id()),
                                person.month().month().getMonthValue()),
                        person.pay().basePay(),
                        null));
        return new SlipSnapshot(
                response(person, SlipKind.ORDINARY, slip, null, null, warnings(person)),
                slip.position(),
                person.attendance().days());
    }

    /** Cedolino con il conguaglio dell'anno, e con la liquidazione se il rapporto finisce. */
    private SlipSnapshot settled(Case person, YearPosition before) {
        int month = person.month().month().getMonthValue();
        LocalDuesDto due = person.month().duesOf(person.id());
        List<SlipCalculator.Line> earnings = new ArrayList<>(earnings(person));
        if (person.leaving()) {
            earnings.addAll(leftovers(person));
        }
        // Prima i conti dell'anno: da li' dipendono le addizionali e il TFR, che poi cambiano solo il netto.
        YearPosition year = before.plus(SlipCalculator.calculate(
                        earnings,
                        situation(
                                person,
                                person.pay().days(),
                                SlipCalculator.Local.NONE,
                                person.pay().basePay(),
                                before))
                .position());
        SlipWarnings warnings = warnings(person);
        LocalDuesDto next = nextDues(person, year, due, warnings);
        YearOpening opening = person.month().openingOf(person.id());
        BigDecimal revaluation = SeverancePay.revaluation(person.tables(), opening.getSeveranceFund(), month);
        BigDecimal matured = opening.getSeveranceFund().add(year.severance());
        SlipCalculator.Local local = LocalTaxes.installments(due, month);
        if (person.leaving()) {
            SlipCalculator.Local rest = LocalTaxes.remaining(due, month);
            local = new SlipCalculator.Local(
                    rest.region().add(next.region()), rest.town().add(next.town()), rest.townAdvance());
            LocalDate start = person.contracts().getFirst().startsOn();
            earnings.addAll(SeverancePay.paid(
                    person.tables(),
                    matured,
                    revaluation,
                    ChronoUnit.DAYS.between(start, person.contracts().getLast().endsOn()) + 1));
            warnings.add(
                    start.getYear() < person.month().month().getYear()
                            && opening.getSeveranceFund().signum() == 0,
                    "Manca il TFR degli anni prima: scrivilo nei dati della persona, altrimenti non viene pagato");
        }
        SlipCalculator.Slip slip = SlipCalculator.calculate(
                earnings,
                situation(person, person.pay().days(), local, person.pay().basePay(), before));
        warnings.settled(before, slip, person.tables());
        return new SlipSnapshot(
                response(
                        person,
                        SlipKind.ORDINARY,
                        slip,
                        person.leaving() ? null : next,
                        person.leaving() ? null : matured.add(revaluation),
                        warnings),
                slip.position(),
                person.attendance().days());
    }

    /** Addizionali sul reddito dell'anno: chi resta le paga l'anno dopo, chi smette subito. */
    private LocalDuesDto nextDues(Case person, YearPosition year, LocalDuesDto due, SlipWarnings warnings) {
        PayProfile profile = person.month().profileOf(person.id());
        int incomeYear = person.month().month().getYear();
        Optional<LocalTax> region = data.localTax(LocalTaxKind.REGION, profile.getRegion(), incomeYear);
        Optional<LocalTax> town = data.localTax(LocalTaxKind.TOWN, profile.getTown(), incomeYear);
        warnings.add(
                region.isEmpty() || town.isEmpty(),
                "Mancano le aliquote delle addizionali " + incomeYear
                        + " di regione o comune della persona: l'importo non è calcolato");
        // Chi non deve IRPEF non deve nemmeno le addizionali.
        boolean taxed = year.taxPaid().signum() > 0;
        return LocalTaxes.next(
                taxed ? LocalTaxes.due(region.orElse(null), year.taxable()) : BigDecimal.ZERO,
                taxed ? LocalTaxes.due(town.orElse(null), year.taxable()) : BigDecimal.ZERO,
                due.townAdvance());
    }

    private static List<SlipCalculator.Line> earnings(Case person) {
        List<SlipCalculator.Line> earnings = new ArrayList<>(person.pay().lines());
        earnings.addAll(AbsencePay.lines(
                person.month().taxRules(),
                person.rules(),
                person.hourly(),
                person.attendance().days()));
        BigDecimal expenses = person.month().taxedExpenses().getOrDefault(person.id(), BigDecimal.ZERO);
        if (expenses.signum() > 0) {
            earnings.add(new SlipCalculator.Line(
                    SlipSection.EARNINGS, "Rimborsi spese da tassare", null, null, expenses, true, true, false));
            earnings.add(SlipCalculator.Line.other("Rimborsi spese già pagati", expenses.negate()));
        }
        person.month().entries().getOrDefault(person.id(), List.of()).stream()
                .map(entry -> SlipLines.of(entry, person.hourly()))
                .forEach(earnings::add);
        return earnings;
    }

    /** Ratei, ferie e permessi maturati e non goduti da chi smette. */
    private List<SlipCalculator.Line> leftovers(Case person) {
        List<SlipCalculator.Line> lines = new ArrayList<>();
        YearMonth month = person.month().month();
        for (SlipKind kind : List.of(SlipKind.THIRTEENTH, SlipKind.FOURTEENTH)) {
            ExtraMonths.left(
                            kind,
                            month,
                            ExtraMonths.payMonth(kind, person.rules(), person.current()),
                            person.contracts())
                    .ifPresent(lines::add);
        }
        BigDecimal hours =
                absences.unusedHours(person.id(), person.contracts().getLast().endsOn());
        if (hours.signum() != 0) {
            BigDecimal amount = hours.multiply(person.hourly()).setScale(2, RoundingMode.HALF_UP);
            lines.add(new SlipCalculator.Line(
                    SlipSection.EARNINGS,
                    "Ferie e permessi non goduti, ore",
                    hours,
                    person.hourly(),
                    amount,
                    true,
                    true,
                    false));
        }
        return lines;
    }

    private static SlipCalculator.Situation situation(
            Case person, int days, SlipCalculator.Local local, BigDecimal basePay, @Nullable YearPosition before) {
        PayTerms current = person.current();
        AgreementRules rules = person.rules();
        BigDecimal company = rules.amount(AgreementRule.COMPANY_PERCENT);
        SlipCalculator.Shares shares = new SlipCalculator.Shares(
                rules.amount(AgreementRule.EMPLOYEE_PERCENT),
                company.signum() == 0 ? person.month().companyPercent() : company,
                rules.amount(AgreementRule.ACCIDENT_PERCENT));
        PayProfile profile = person.month().profileOf(person.id());
        BigDecimal fullYear = MonthPay.monthly(current)
                .multiply(BigDecimal.valueOf(current.monthsPerYear()))
                .multiply(BigDecimal.ONE.subtract(shares.employee().movePointLeft(2)));
        PensionFund fund = person.month().fundOf(person.id());
        SlipCalculator.Pension pension = null;
        if (fund != null) {
            boolean onBasePay = fund.getBase() == PensionBase.BASE_PAY;
            PensionChoice.Percents percents = profile.getPension().percents();
            pension = new SlipCalculator.Pension(
                    onBasePay ? basePay : null, percents.employee(), percents.company(), percents.severance());
            BigDecimal monthly = onBasePay ? MonthPay.share(current.basePay(), current) : MonthPay.monthly(current);
            fullYear = fullYear.subtract(TaxTables.percent(
                    monthly.multiply(BigDecimal.valueOf(current.monthsPerYear())), percents.employee()));
        }
        return new SlipCalculator.Situation(
                person.tables(),
                new SlipCalculator.Person(
                        days,
                        fullYear.multiply(
                                MonthPay.yearShare(person.month().month().getYear(), person.contracts())),
                        fullYear,
                        profile.getOtherIncome(),
                        profile.getOtherDeductions(),
                        profile.isBonuses(),
                        profile.isFixedTerm()),
                shares,
                local,
                pension,
                before);
    }

    /** Parte di tredicesima o quattordicesima che viene dalla paga base. */
    private static BigDecimal extraBase(Case person, SlipCalculator.Line line) {
        BigDecimal monthly = MonthPay.monthly(person.current());
        return monthly.signum() == 0
                ? BigDecimal.ZERO
                : line.amount()
                        .multiply(MonthPay.share(person.current().basePay(), person.current()))
                        .divide(monthly, 2, RoundingMode.HALF_UP);
    }

    private static @Nullable SlipPension pension(Case person, SlipCalculator.PensionShare share) {
        PensionFund fund = person.month().fundOf(person.id());
        if (fund == null) {
            return null;
        }
        PensionChoice choice = person.month().profileOf(person.id()).getPension();
        return new SlipPension(
                fund.getId(),
                fund.getName(),
                choice.getFrom(),
                choice.isAutomatic(),
                share.base(),
                choice.percents().employee(),
                share.employee(),
                choice.percents().company(),
                share.company(),
                share.severance());
    }

    private static SlipWarnings warnings(Case person) {
        return new SlipWarnings()
                .rules(person.month().taxRules(), person.month().month().getYear())
                .attendance(person.attendance())
                .seniority(person.current(), person.month().month().atDay(1));
    }

    private static SlipResponse response(
            Case person,
            SlipKind kind,
            SlipCalculator.Slip slip,
            @Nullable LocalDuesDto next,
            @Nullable BigDecimal fund,
            SlipWarnings warnings) {
        Attendance attendance = person.attendance();
        PayTerms current = person.current();
        boolean ordinary = kind == SlipKind.ORDINARY;
        if (ordinary) {
            warnings.totals(slip.totals(), attendance, person.tables());
        }
        return new SlipResponse(
                person.id(),
                attendance.name(),
                attendance.taxCode(),
                person.month().jobTitles().get(person.id()),
                person.contracts().getFirst().startsOn(),
                person.month().month().atDay(1),
                kind,
                current.agreementName(),
                current.level(),
                current.partTimePercent(),
                MonthPay.monthly(current),
                person.hourly(),
                ordinary ? attendance.total(AttendanceDay::worked) : BigDecimal.ZERO,
                ordinary ? attendance.absent(LeaveType.VACATION) : BigDecimal.ZERO,
                ordinary ? attendance.absent(LeaveType.PERMIT) : BigDecimal.ZERO,
                slip.lines().stream().map(SlipLines::toResponse).toList(),
                slip.totals(),
                next,
                fund,
                ordinary ? attendance.total(AttendanceDay::extra) : BigDecimal.ZERO,
                ordinary
                        ? person.month().entries().getOrDefault(person.id(), List.of()).stream()
                                .map(SlipLines::toResponse)
                                .toList()
                        : List.of(),
                warnings.list(),
                pension(person, slip.pension()),
                null);
    }
}
