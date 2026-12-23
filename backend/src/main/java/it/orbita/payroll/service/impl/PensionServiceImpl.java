package it.orbita.payroll.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.PayProfileRepository;
import it.orbita.payroll.dao.PayrollMonthRepository;
import it.orbita.payroll.dao.PensionFundRepository;
import it.orbita.payroll.dao.PensionReportRepository;
import it.orbita.payroll.dto.PensionFundRequest;
import it.orbita.payroll.dto.PensionFundResponse;
import it.orbita.payroll.dto.PensionReportResponse;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.entity.PayrollMonth;
import it.orbita.payroll.entity.PayrollSettings;
import it.orbita.payroll.entity.PensionFund;
import it.orbita.payroll.entity.PensionReport;
import it.orbita.payroll.exception.PayrollErrorCode;
import it.orbita.payroll.service.PensionService;
import it.orbita.payroll.util.PensionFundTemplates;
import it.orbita.payroll.util.PensionStatement;
import it.orbita.payroll.util.SlipSnapshot;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.table.TableWriter;
import it.orbita.shared.util.Slugs;

@Service
@Transactional(readOnly = true)
class PensionServiceImpl implements PensionService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String ACTIVITY = "PAYROLL_PENSION_CHANGED";

    private final PensionFundRepository funds;
    private final PensionReportRepository reports;
    private final PayProfileRepository profiles;
    private final PayrollMonthRepository months;
    private final ClosedSlipServiceImpl closed;
    private final PayrollSettingsServiceImpl settings;
    private final ActivityLog activities;
    private final Clock clock;

    PensionServiceImpl(
            PensionFundRepository funds,
            PensionReportRepository reports,
            PayProfileRepository profiles,
            PayrollMonthRepository months,
            ClosedSlipServiceImpl closed,
            PayrollSettingsServiceImpl settings,
            ActivityLog activities,
            Clock clock) {
        this.funds = funds;
        this.reports = reports;
        this.profiles = profiles;
        this.months = months;
        this.closed = closed;
        this.settings = settings;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public List<PensionFundResponse> funds() {
        return funds.findAllByOrderByNameAsc().stream()
                .map(PensionServiceImpl::toResponse)
                .toList();
    }

    @Override
    public List<PensionFundRequest> templates() {
        return PensionFundTemplates.all();
    }

    @Override
    @Transactional
    public PensionFundResponse create(PensionFundRequest request) {
        return save(new PensionFund(), request);
    }

    @Override
    @Transactional
    public PensionFundResponse update(UUID id, PensionFundRequest request) {
        PensionFund fund = find(id);
        if (fund.getPeriod() != request.period() && reports.existsByFundId(id)) {
            throw new BusinessRuleException(
                    PayrollErrorCode.IN_USE, "Ci sono distinte già inviate: la frequenza non si può più cambiare");
        }
        return save(fund, request);
    }

    private PensionFundResponse save(PensionFund fund, PensionFundRequest request) {
        funds.findAll().stream()
                .filter(other -> !other.equals(fund)
                        && other.getName().equalsIgnoreCase(request.name().strip()))
                .findFirst()
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            PayrollErrorCode.DUPLICATE_NAME, "Esiste già un fondo con questo nome");
                });
        fund.update(new PensionFund.Details(
                request.name(),
                request.registerNumber(),
                request.iban(),
                request.base(),
                request.employeePercent(),
                request.companyPercent(),
                request.severancePercent(),
                request.period(),
                request.dueDay(),
                request.referencePattern(),
                request.notes()));
        activities.record(ACTIVITY, "Fondo pensione " + fund.getName() + " salvato");
        return toResponse(funds.save(fund));
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        PensionFund fund = find(id);
        if (profiles.existsByPensionFundId(id) || reports.existsByFundId(id)) {
            throw new BusinessRuleException(
                    PayrollErrorCode.IN_USE, "Il fondo ha degli iscritti o delle distinte: non si può eliminare");
        }
        funds.delete(fund);
        activities.record(ACTIVITY, "Fondo pensione " + fund.getName() + " eliminato");
    }

    /** Mesi chiusi di un anno: cedolini e stato, letti una volta per tutti i fondi. */
    private record Year(Map<YearMonth, PayrollMonth> months, Map<YearMonth, List<SlipResponse>> slips) {

        List<SlipResponse> of(List<YearMonth> period) {
            return period.stream()
                    .flatMap(month -> slips.getOrDefault(month, List.of()).stream())
                    .toList();
        }
    }

    private Year load(LocalDate from, LocalDate to) {
        Map<YearMonth, PayrollMonth> found = new HashMap<>();
        Map<YearMonth, List<SlipResponse>> slips = new HashMap<>();
        for (PayrollMonth month : months.findByMonthBetweenOrderByMonth(from, to)) {
            YearMonth key = YearMonth.from(month.getMonth());
            found.put(key, month);
            slips.put(
                    key,
                    closed.of(month.getMonth()).orElseThrow().stream()
                            .map(SlipSnapshot::slip)
                            .toList());
        }
        return new Year(found, slips);
    }

    @Override
    public List<PensionReportResponse> reports(int year) {
        Year data = load(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
        return funds.findAllByOrderByNameAsc().stream()
                .flatMap(fund -> Stream.iterate(
                                LocalDate.of(year, 1, 1),
                                from -> from.getYear() == year,
                                from -> PensionStatement.months(fund.getPeriod(), from)
                                        .getLast()
                                        .plusMonths(1)
                                        .atDay(1))
                        .map(from -> report(fund, from, data)))
                .filter(report -> report.members() > 0)
                .sorted(Comparator.comparing(PensionReportResponse::from)
                        .reversed()
                        .thenComparing(PensionReportResponse::fundName))
                .toList();
    }

    private PensionReportResponse report(PensionFund fund, LocalDate from, Year data) {
        List<YearMonth> period = PensionStatement.months(fund.getPeriod(), from);
        PensionStatement statement = statement(fund, from, data);
        List<PayrollMonth> found = period.stream()
                .map(data.months()::get)
                .filter(month -> month != null)
                .toList();
        PayrollSettings.Company company = settings.company();
        Optional<PensionReport> sent = reports.findByFundIdAndFrom(fund.getId(), from);
        return new PensionReportResponse(
                fund.getId(),
                fund.getName(),
                from,
                statement.label(),
                statement.size(),
                statement.employee(),
                statement.company(),
                statement.severance(),
                statement.total(),
                period.size() - found.size(),
                found.stream().allMatch(PayrollMonth::isOfficial),
                PensionStatement.dueOn(fund.getPeriod(), from, fund.getDueDay()),
                fund.details().iban(),
                statement.reference(fund.getReferencePattern(), company.name(), company.taxCode()),
                sent.map(PensionReport::getSentOn).orElse(null),
                sent.map(PensionReport::getSentBy).orElse(null),
                sent.map(PensionReport::getTotal).orElse(null));
    }

    private static PensionStatement statement(PensionFund fund, LocalDate from, Year data) {
        return new PensionStatement(
                fund.getId(), fund.getPeriod(), from, data.of(PensionStatement.months(fund.getPeriod(), from)));
    }

    /** Dati del solo periodo chiesto, che deve cominciare nel giorno giusto. */
    private Year period(PensionFund fund, LocalDate from) {
        if (!PensionStatement.start(fund.getPeriod(), from).equals(from)) {
            throw refused("Il periodo della distinta non è valido");
        }
        return load(
                from, PensionStatement.months(fund.getPeriod(), from).getLast().atEndOfMonth());
    }

    @Override
    public TableFile export(UUID fundId, LocalDate from, TableFormat format) {
        PensionFund fund = find(fundId);
        Year data = period(fund, from);
        PensionReportResponse report = report(fund, from, data);
        List<String> notes = new ArrayList<>();
        note(notes, "IBAN del fondo", report.iban());
        note(notes, "Causale del bonifico", report.reference());
        notes.add("Da versare entro il " + DAY.format(report.dueOn()) + ".");
        if (report.openMonths() > 0) {
            notes.add("Mesi del periodo ancora da chiudere: " + report.openMonths() + ". La distinta è provvisoria.");
        }
        if (!report.official()) {
            notes.add("Contiene mesi di prova, senza valore ufficiale: non va mandata al fondo.");
        }
        PensionStatement statement = statement(fund, from, data);
        if (!statement.withoutTaxCode().isEmpty()) {
            notes.add("Manca il codice fiscale di: " + String.join(", ", statement.withoutTaxCode()) + ".");
        }
        return new TableFile(
                "distinta-" + Slugs.of(fund.getName()) + "-" + from + "." + format.extension(),
                format.mediaType(),
                TableWriter.write(statement.table(fund.getName(), notes), format));
    }

    private static void note(List<String> notes, String label, @Nullable String value) {
        if (value != null) {
            notes.add(label + ": " + value);
        }
    }

    @Override
    @Transactional
    public PensionReportResponse markSent(UUID fundId, LocalDate from) {
        PensionFund fund = find(fundId);
        Year data = period(fund, from);
        PensionReportResponse report = report(fund, from, data);
        if (report.openMonths() > 0) {
            throw refused("Prima vanno chiusi tutti i mesi del periodo");
        }
        if (report.members() == 0) {
            throw refused("In questo periodo non c'è niente da versare al fondo");
        }
        PensionReport target =
                reports.findByFundIdAndFrom(fundId, from).orElseGet(() -> new PensionReport(fundId, from));
        target.sent(
                LocalDate.now(clock.withZone(ZoneId.of("Europe/Rome"))),
                CurrentUser.displayName().orElse(null),
                report.total());
        reports.saveAndFlush(target);
        activities.record(ACTIVITY, "Distinta di " + fund.getName() + ", " + report.label() + ", inviata");
        return report(fund, from, data);
    }

    @Override
    @Transactional
    public PensionReportResponse undoSent(UUID fundId, LocalDate from) {
        PensionFund fund = find(fundId);
        reports.findByFundIdAndFrom(fundId, from).ifPresent(reports::delete);
        reports.flush();
        activities.record(ACTIVITY, "Distinta di " + fund.getName() + " del " + from + " non più segnata come inviata");
        return report(fund, from, period(fund, from));
    }

    private PensionFund find(UUID id) {
        return funds.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fondo pensione", id));
    }

    private static BusinessRuleException refused(String message) {
        return new BusinessRuleException(PayrollErrorCode.MONTH_STATE, message);
    }

    private static PensionFundResponse toResponse(PensionFund fund) {
        PensionFund.Details d = fund.details();
        return new PensionFundResponse(
                fund.getId(),
                d.name(),
                d.registerNumber(),
                d.iban(),
                d.base(),
                d.employeePercent(),
                d.companyPercent(),
                d.severancePercent(),
                d.period(),
                d.dueDay(),
                d.referencePattern(),
                d.notes());
    }
}
