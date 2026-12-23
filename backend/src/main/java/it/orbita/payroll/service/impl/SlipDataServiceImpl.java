package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.LocalDuesRepository;
import it.orbita.payroll.dao.LocalTaxRepository;
import it.orbita.payroll.dao.PayEntryRepository;
import it.orbita.payroll.dao.PayProfileRepository;
import it.orbita.payroll.dao.PensionFundRepository;
import it.orbita.payroll.dao.YearOpeningRepository;
import it.orbita.payroll.dto.LocalDuesDto;
import it.orbita.payroll.entity.AgreementRules;
import it.orbita.payroll.entity.LocalDues;
import it.orbita.payroll.entity.LocalTax;
import it.orbita.payroll.entity.PayEntry;
import it.orbita.payroll.entity.PayProfile;
import it.orbita.payroll.entity.PensionChoice;
import it.orbita.payroll.entity.PensionFund;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.entity.YearOpening;
import it.orbita.payroll.model.LocalTaxKind;
import it.orbita.payroll.util.MonthPay;
import it.orbita.workforce.dto.Attendance;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.PayTerms;
import it.orbita.workforce.service.AttendanceService;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.ExpenseService;
import it.orbita.workforce.service.PayService;

/** Legge tutto quello che serve ai cedolini di un mese. */
@Service
@Transactional(readOnly = true)
class SlipDataServiceImpl {

    private final AttendanceService attendances;
    private final EmployeeService employees;
    private final PayService pay;
    private final ExpenseService expenses;
    private final PayrollRulesServiceImpl rules;
    private final PayEntryRepository entries;
    private final PayProfileRepository profiles;
    private final LocalDuesRepository dues;
    private final YearOpeningRepository openings;
    private final LocalTaxRepository localTaxes;
    private final PensionFundRepository funds;

    SlipDataServiceImpl(
            AttendanceService attendances,
            EmployeeService employees,
            PayService pay,
            ExpenseService expenses,
            PayrollRulesServiceImpl rules,
            PayEntryRepository entries,
            PayProfileRepository profiles,
            LocalDuesRepository dues,
            YearOpeningRepository openings,
            LocalTaxRepository localTaxes,
            PensionFundRepository funds) {
        this.attendances = attendances;
        this.employees = employees;
        this.pay = pay;
        this.expenses = expenses;
        this.rules = rules;
        this.entries = entries;
        this.profiles = profiles;
        this.dues = dues;
        this.openings = openings;
        this.localTaxes = localTaxes;
        this.funds = funds;
    }

    /**
     * Dati comuni ai cedolini di un mese.
     *
     * @param people presenze di chi ha un contratto nel mese
     * @param taxedExpenses parte tassata dei rimborsi spese pagati nel mese
     */
    record MonthData(
            YearMonth month,
            List<Attendance> people,
            Map<UUID, List<PayTerms>> terms,
            TaxRules taxRules,
            Map<UUID, List<PayEntry>> entries,
            Map<UUID, PayProfile> profiles,
            Map<UUID, LocalDues> dues,
            Map<UUID, YearOpening> openings,
            Map<UUID, BigDecimal> taxedExpenses,
            Map<UUID, String> jobTitles,
            BigDecimal companyPercent,
            Map<UUID, PensionFund> funds) {

        LocalDuesDto duesOf(UUID person) {
            LocalDues due = dues.getOrDefault(person, new LocalDues(person, month.getYear()));
            return new LocalDuesDto(due.getRegion(), due.getTown(), due.getTownAdvance());
        }

        YearOpening openingOf(UUID person) {
            return openings.getOrDefault(person, new YearOpening(person, month.getYear()));
        }

        /** Fondo a cui si versa in questo mese; nullo se il TFR resta in azienda. */
        @Nullable
        PensionFund fundOf(UUID person) {
            PensionChoice choice = profileOf(person).getPension();
            return choice.covers(month) ? funds.get(choice.getFundId()) : null;
        }

        PayProfile profileOf(UUID person) {
            return profiles.getOrDefault(person, new PayProfile(person));
        }
    }

    MonthData load(YearMonth month) {
        LocalDate first = month.atDay(1);
        Map<UUID, List<PayTerms>> terms = pay.terms();
        return new MonthData(
                month,
                attendances.month(first).stream()
                        .filter(person -> !MonthPay.during(month, terms.getOrDefault(person.employeeId(), List.of()))
                                .isEmpty())
                        .toList(),
                terms,
                rules.taxRules(first),
                entries.ofMonth(first).stream().collect(Collectors.groupingBy(PayEntry::getEmployeeId)),
                byPerson(profiles.findAll(), PayProfile::getEmployeeId),
                byPerson(dues.findByYear(month.getYear()), LocalDues::getEmployeeId),
                byPerson(openings.findByYear(month.getYear()), YearOpening::getEmployeeId),
                expenses.taxedReimbursements(first, month.atEndOfMonth()),
                employees.directory().stream()
                        .filter(person -> person.jobTitle() != null)
                        .collect(Collectors.toMap(EmployeeSummary::id, EmployeeSummary::jobTitle)),
                pay.settings().contributionPercent(),
                byPerson(funds.findAll(), PensionFund::getId));
    }

    AgreementRules agreementRules(PayTerms terms) {
        return rules.agreementRules(terms.agreementId(), terms.agreementName());
    }

    /** Addizionale di un posto per i redditi di un anno, se qualcuno l'ha inserita. */
    Optional<LocalTax> localTax(LocalTaxKind kind, @Nullable String place, int year) {
        return place == null
                ? Optional.empty()
                : localTaxes.findAllByOrderByIncomeYearDescKindAscNameAsc().stream()
                        .filter(tax -> tax.getKind() == kind
                                && tax.getIncomeYear() == year
                                && tax.getName().equalsIgnoreCase(place))
                        .findFirst();
    }

    private static <T> Map<UUID, T> byPerson(List<T> found, Function<T, UUID> person) {
        return found.stream().collect(Collectors.toMap(person, Function.identity()));
    }
}
