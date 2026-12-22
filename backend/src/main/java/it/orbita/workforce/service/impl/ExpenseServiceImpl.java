package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.identity.model.Permission;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.ExpenseReportRepository;
import it.orbita.workforce.dao.ExpenseSettingsRepository;
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.ExpenseFile;
import it.orbita.workforce.dto.ExpenseItemRequest;
import it.orbita.workforce.dto.ExpenseItemResponse;
import it.orbita.workforce.dto.ExpenseReportRequest;
import it.orbita.workforce.dto.ExpenseReportResponse;
import it.orbita.workforce.dto.ExpenseSettingsDto;
import it.orbita.workforce.dto.MyExpenses;
import it.orbita.workforce.dto.ReimburseRequest;
import it.orbita.workforce.dto.TargetExpense;
import it.orbita.workforce.dto.WorkTarget;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.entity.ExpenseItem;
import it.orbita.workforce.entity.ExpenseReport;
import it.orbita.workforce.entity.ExpenseSettings;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.ExpenseKind;
import it.orbita.workforce.model.ExpenseStatus;
import it.orbita.workforce.service.ExpenseService;
import it.orbita.workforce.service.WorkTargetSource;
import it.orbita.workforce.util.ExpenseTaxes;

@Service
@Transactional(readOnly = true)
class ExpenseServiceImpl implements ExpenseService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final String ACTIVITY = "EXPENSE_REPORT_CHANGED";

    private final ExpenseReportRepository reports;
    private final ExpenseSettingsRepository settingsRows;
    private final ExpenseReceiptServiceImpl receipts;
    private final EmployeeRepository employees;
    private final TeamServiceImpl team;
    private final List<WorkTargetSource> targets;
    private final ActivityLog activities;
    private final Clock clock;

    ExpenseServiceImpl(
            ExpenseReportRepository reports,
            ExpenseSettingsRepository settingsRows,
            ExpenseReceiptServiceImpl receipts,
            EmployeeRepository employees,
            TeamServiceImpl team,
            List<WorkTargetSource> targets,
            ActivityLog activities,
            Clock clock) {
        this.reports = reports;
        this.settingsRows = settingsRows;
        this.receipts = receipts;
        this.employees = employees;
        this.team = team;
        this.targets = List.copyOf(targets);
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public MyExpenses mine() {
        Employee me = team.requireMe();
        return new MyExpenses(
                toResponses(reports.findByEmployeeIdOrderByStartsOnDescCreatedAtDesc(me.getId())),
                targetsOf(me.getId()),
                settings());
    }

    private List<WorkTarget> targetsOf(UUID employeeId) {
        return targets.stream()
                .flatMap(source -> source.targets(employeeId).stream())
                .toList();
    }

    @Override
    @Transactional
    public ExpenseReportResponse create(ExpenseReportRequest request) {
        ExpenseReport report = new ExpenseReport(team.requireMe().getId());
        write(report, request);
        return toResponse(reports.saveAndFlush(report));
    }

    @Override
    @Transactional
    public ExpenseReportResponse update(UUID id, ExpenseReportRequest request) {
        ExpenseReport report = requireMine(id);
        write(report, request);
        return toResponse(reports.saveAndFlush(report));
    }

    private void write(ExpenseReport report, ExpenseReportRequest request) {
        ExpenseSettings rules = currentSettings();
        report.update(new ExpenseReport.Details(
                request.title(),
                request.area(),
                request.destination(),
                request.startsOn(),
                request.endsOn(),
                request.targetId(),
                targetLabel(report, request.targetId()),
                request.allowanceDays(),
                cents(rules.allowance(request.area()).multiply(request.allowanceDays()))));
        report.replaceItems(request.items().stream()
                .map(item -> new ExpenseReport.ItemChange(item.id(), toData(item, request, rules)))
                .toList());
        report.tax(ExpenseTaxes.taxable(report, rules));
    }

    private @Nullable String targetLabel(ExpenseReport report, @Nullable UUID targetId) {
        if (targetId == null) {
            return null;
        }
        // Una commessa chiusa dopo resta dov'era gia' scritta.
        return targetsOf(report.getEmployeeId()).stream()
                .filter(target -> target.id().equals(targetId))
                .map(WorkTarget::label)
                .findFirst()
                .or(() -> Optional.ofNullable(report.getTargetLabel())
                        .filter(label -> targetId.equals(report.getTargetId())))
                .orElseThrow(() -> invalid("Il lavoro scelto non ti e' assegnato"));
    }

    private static ExpenseItem.Data toData(
            ExpenseItemRequest item, ExpenseReportRequest report, ExpenseSettings rules) {
        if (item.day().isBefore(report.startsOn()) || item.day().isAfter(report.endsOn())) {
            throw invalid("\"" + item.description() + "\" non cade nei giorni della nota spese");
        }
        boolean rebillable = item.rebillable() && report.targetId() != null;
        if (item.kind() != ExpenseKind.CAR) {
            if (item.amount() == null) {
                throw invalid("Manca l'importo di \"" + item.description() + "\"");
            }
            return new ExpenseItem.Data(
                    item.day(),
                    item.kind(),
                    item.description(),
                    cents(item.amount()),
                    null,
                    item.traceable(),
                    rebillable);
        }
        BigDecimal rate = rules.getMileageRate();
        if (rate == null) {
            throw invalid("L'azienda non ha ancora indicato il rimborso per chilometro");
        }
        if (item.km() == null) {
            throw invalid("Mancano i chilometri di \"" + item.description() + "\"");
        }
        return new ExpenseItem.Data(
                item.day(),
                item.kind(),
                item.description(),
                cents(rate.multiply(item.km())),
                item.km(),
                true,
                rebillable);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        ExpenseReport report = requireMine(id);
        report.requireEditable();
        reports.delete(report);
    }

    @Override
    @Transactional
    public ExpenseReportResponse attach(UUID id, UUID itemId, ExpenseFile file) {
        ExpenseReport report = requireMine(id);
        report.requireEditable();
        requireItem(report, itemId);
        receipts.save(itemId, file);
        return toResponse(report);
    }

    @Override
    @Transactional
    public ExpenseReportResponse submit(UUID id) {
        ExpenseReport report = requireMine(id);
        if (report.total().signum() == 0) {
            throw invalid("La nota spese e' vuota");
        }
        if (currentSettings().isReceiptsRequired()) {
            Map<UUID, String> names = receipts.names(List.of(report));
            report.getItems().stream()
                    .filter(item -> item.getKind() != ExpenseKind.CAR && !names.containsKey(item.getId()))
                    .findFirst()
                    .ifPresent(item -> {
                        throw invalid("Manca la ricevuta di \"" + item.getDescription() + "\"");
                    });
        }
        report.submit(clock.instant());
        String what = team.requireMe().fullName() + " ha mandato la nota spese \"" + report.getTitle() + "\"";
        activities.record(ACTIVITY, what);
        team.notifyApprovers(
                report.getEmployeeId(),
                what,
                what + " di " + euros(report.total()) + ".\nLa trovi in Orbita, in Approvazioni.");
        return toResponse(report);
    }

    @Override
    @Transactional
    public ExpenseReportResponse withdraw(UUID id) {
        ExpenseReport report = requireMine(id);
        report.withdraw();
        return toResponse(report);
    }

    @Override
    public ExpenseFile receipt(UUID id, UUID itemId) {
        ExpenseReport report = reports.findById(id)
                .filter(this::canRead)
                .orElseThrow(() -> new ResourceNotFoundException("Nota spese", id));
        requireItem(report, itemId);
        return receipts.get(itemId);
    }

    private boolean canRead(ExpenseReport report) {
        return CurrentUser.hasAuthority(Permission.EXPENSES_MANAGE.name())
                || team.group().contains(report.getEmployeeId())
                || CurrentUser.hasAuthority(Permission.PERSONNEL_MANAGE.name());
    }

    @Override
    public List<ExpenseReportResponse> toDecide() {
        Set<UUID> people = team.approvable();
        return people.isEmpty()
                ? List.of()
                : toResponses(reports.findByEmployeeIdInAndStatusOrderByStartsOn(people, ExpenseStatus.SUBMITTED));
    }

    @Override
    @Transactional
    public ExpenseReportResponse decide(UUID id, DecisionRequest decision) {
        ExpenseReport report = reports.lockById(id)
                .filter(found -> found.getStatus() != ExpenseStatus.DRAFT)
                .filter(found -> team.approvable().contains(found.getEmployeeId()))
                .orElseThrow(() -> new ResourceNotFoundException("Nota spese", id));
        String by = CurrentUser.displayName().orElse("Orbita");
        if (decision.approved()) {
            report.approve(by);
        } else {
            if (targets.stream().anyMatch(source -> source.charged(id))) {
                throw invalid("La nota spese e' gia' in una fattura: per correggerla serve prima una nota di credito");
            }
            report.reject(by, decision.reason());
        }
        String outcome = decision.approved() ? " approvata" : " da correggere";
        activities.record(ACTIVITY, "Nota spese \"" + report.getTitle() + "\"" + outcome);
        String subject = "Nota spese \"" + report.getTitle() + "\"" + outcome;
        team.notify(
                report.getEmployeeId(),
                subject,
                subject + ". Ha risposto " + by + "."
                        + (report.getReason() == null ? "" : "\nMotivo: " + report.getReason()));
        return toResponse(report);
    }

    @Override
    public List<ExpenseReportResponse> payable() {
        return toResponses(
                reports.findPayable(LocalDate.now(clock.withZone(ZONE)).minusYears(1)));
    }

    @Override
    @Transactional
    public void reimburse(ReimburseRequest request) {
        for (UUID id : request.ids().stream().distinct().sorted().toList()) {
            ExpenseReport report =
                    reports.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Nota spese", id));
            report.reimburse(request.paidOn());
            activities.record(ACTIVITY, "Nota spese \"" + report.getTitle() + "\" rimborsata");
        }
    }

    @Override
    public ExpenseSettingsDto settings() {
        ExpenseSettings s = currentSettings();
        return new ExpenseSettingsDto(
                s.getMileageRate(),
                s.getAllowanceItaly(),
                s.getAllowanceAbroad(),
                s.getExemptItaly(),
                s.getExemptAbroad(),
                s.isReceiptsRequired());
    }

    @Override
    @Transactional
    public ExpenseSettingsDto updateSettings(ExpenseSettingsDto request) {
        ExpenseSettings current = currentSettings();
        current.update(
                request.mileageRate(),
                request.allowanceItaly(),
                request.allowanceAbroad(),
                request.exemptItaly(),
                request.exemptAbroad(),
                request.receiptsRequired());
        settingsRows.save(current);
        activities.record("EXPENSE_SETTINGS_CHANGED", "Regole di trasferte e note spese modificate");
        return request;
    }

    @Override
    public Map<UUID, BigDecimal> taxedReimbursements(LocalDate from, LocalDate to) {
        return reports.findByReimbursedOnBetween(from, to).stream()
                .collect(Collectors.toMap(ExpenseReport::getEmployeeId, ExpenseReport::getTaxable, BigDecimal::add));
    }

    @Override
    public List<TargetExpense> onTargets(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return reports
                .findByTargetIdInAndStatusInOrderByEndsOn(
                        ids, List.of(ExpenseStatus.APPROVED, ExpenseStatus.REIMBURSED))
                .stream()
                .map(report -> new TargetExpense(
                        report.getId(),
                        Objects.requireNonNull(report.getTargetId()),
                        report.getEmployeeId(),
                        report.getTitle(),
                        report.getEndsOn(),
                        report.total(),
                        report.rebillable()))
                .toList();
    }

    private ExpenseReport requireMine(UUID id) {
        UUID me = team.requireMe().getId();
        return reports.lockById(id)
                .filter(report -> report.getEmployeeId().equals(me))
                .orElseThrow(() -> new ResourceNotFoundException("Nota spese", id));
    }

    private static void requireItem(ExpenseReport report, UUID itemId) {
        if (report.getItems().stream().noneMatch(item -> item.getId().equals(itemId))) {
            throw new ResourceNotFoundException("Spesa", itemId);
        }
    }

    private ExpenseSettings currentSettings() {
        return settingsRows.findFirstByOrderByCreatedAtAsc().orElseGet(ExpenseSettings::new);
    }

    private ExpenseReportResponse toResponse(ExpenseReport report) {
        return toResponses(List.of(report)).getFirst();
    }

    private List<ExpenseReportResponse> toResponses(List<ExpenseReport> list) {
        Map<UUID, String> files = receipts.names(list);
        Map<UUID, String> people =
                employees
                        .findAllById(list.stream()
                                .map(ExpenseReport::getEmployeeId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(Employee::getId, Employee::fullName));
        return list.stream()
                .map(r -> new ExpenseReportResponse(
                        r.getId(),
                        people.get(r.getEmployeeId()),
                        r.getTitle(),
                        r.getArea(),
                        r.getDestination(),
                        r.getStartsOn(),
                        r.getEndsOn(),
                        r.getTargetId(),
                        r.getTargetLabel(),
                        r.getAllowanceDays(),
                        r.getAllowance(),
                        r.getItems().stream()
                                .map(item -> new ExpenseItemResponse(
                                        item.getId(),
                                        item.getDay(),
                                        item.getKind(),
                                        item.getDescription(),
                                        item.getAmount(),
                                        item.getKm(),
                                        item.isTraceable(),
                                        item.isRebillable(),
                                        files.get(item.getId())))
                                .toList(),
                        r.total(),
                        r.getTaxable(),
                        r.rebillable(),
                        r.getStatus(),
                        r.getDecidedBy(),
                        r.getReason(),
                        r.getReimbursedOn()))
                .toList();
    }

    private static BigDecimal cents(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String euros(BigDecimal value) {
        return value.toPlainString().replace('.', ',') + " euro";
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(WorkforceErrorCode.INVALID_EXPENSE, message);
    }
}
