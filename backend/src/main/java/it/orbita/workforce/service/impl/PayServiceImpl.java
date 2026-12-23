package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.workforce.dao.CostSettingsRepository;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.EmploymentContractRepository;
import it.orbita.workforce.dao.LaborAgreementRepository;
import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.ContractResponse;
import it.orbita.workforce.dto.CostPeriod;
import it.orbita.workforce.dto.CostSettingsDto;
import it.orbita.workforce.dto.LaborCost;
import it.orbita.workforce.dto.PayAlertResponse;
import it.orbita.workforce.dto.PaySheetResponse;
import it.orbita.workforce.dto.PayTerms;
import it.orbita.workforce.dto.SeniorityTerms;
import it.orbita.workforce.entity.AgreementMinimum;
import it.orbita.workforce.entity.CostSettings;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.entity.EmploymentContract;
import it.orbita.workforce.entity.LaborAgreement;
import it.orbita.workforce.entity.Terms;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.service.PayService;
import it.orbita.workforce.util.LaborCosts;

/** Nel registro attivita' non finiscono gli importi: lo legge anche chi non vede gli stipendi. */
@Service
@Transactional(readOnly = true)
class PayServiceImpl implements PayService {

    private static final BigDecimal FULL_TIME = new BigDecimal(100);
    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String ACTIVITY = "EMPLOYMENT_CONTRACT_CHANGED";

    private final EmployeeRepository employees;
    private final EmploymentContractRepository contracts;
    private final LaborAgreementRepository agreements;
    private final CostSettingsRepository settings;
    private final ActivityLog activities;
    private final Clock clock;

    PayServiceImpl(
            EmployeeRepository employees,
            EmploymentContractRepository contracts,
            LaborAgreementRepository agreements,
            CostSettingsRepository settings,
            ActivityLog activities,
            Clock clock) {
        this.employees = employees;
        this.contracts = contracts;
        this.agreements = agreements;
        this.settings = settings;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public PaySheetResponse sheet(UUID employeeId) {
        return toSheet(find(employeeId));
    }

    @Override
    @Transactional
    public PaySheetResponse addContract(UUID employeeId, ContractRequest request) {
        Employee employee = find(employeeId);
        contracts.findByEmployeeIdOrderByStartsOnDesc(employeeId).stream()
                .filter(open -> open.getEndsOn() == null && open.getStartsOn().isBefore(request.startsOn()))
                .findFirst()
                .ifPresent(open ->
                        open.period(open.getStartsOn(), request.startsOn().minusDays(1)));
        EmploymentContract contract = new EmploymentContract(employeeId);
        apply(employee, contract, request);
        contracts.save(contract);
        activities.record(ACTIVITY, "Contratto di " + employee.fullName() + " aggiunto");
        return toSheet(employee);
    }

    @Override
    @Transactional
    public PaySheetResponse updateContract(UUID employeeId, UUID contractId, ContractRequest request) {
        Employee employee = find(employeeId);
        apply(employee, findContract(employeeId, contractId), request);
        activities.record(ACTIVITY, "Contratto di " + employee.fullName() + " modificato");
        return toSheet(employee);
    }

    @Override
    @Transactional
    public PaySheetResponse deleteContract(UUID employeeId, UUID contractId) {
        Employee employee = find(employeeId);
        contracts.delete(findContract(employeeId, contractId));
        activities.record(ACTIVITY, "Contratto di " + employee.fullName() + " eliminato");
        return toSheet(employee);
    }

    @Override
    public List<PayAlertResponse> alerts() {
        LocalDate today = today();
        Map<UUID, Employee> active = employees.findAll().stream()
                .filter(Employee::isActive)
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        Map<UUID, LaborAgreement> byId =
                agreements.findAll().stream().collect(Collectors.toMap(LaborAgreement::getId, Function.identity()));
        return contracts.findAll().stream()
                .filter(contract -> active.containsKey(contract.getEmployeeId()) && contract.isActiveOn(today))
                .filter(contract -> contract.getAgreementId() != null)
                .flatMap(
                        contract -> alert(
                                active.get(contract.getEmployeeId()),
                                contract,
                                byId.get(contract.getAgreementId()),
                                today)
                                .stream())
                .sorted(Comparator.comparing(PayAlertResponse::from).thenComparing(PayAlertResponse::employeeName))
                .toList();
    }

    @Override
    public Map<UUID, List<CostPeriod>> hourlyCosts() {
        Map<UUID, LaborAgreement> byId =
                agreements.findAll().stream().collect(Collectors.toMap(LaborAgreement::getId, Function.identity()));
        CostSettingsDto parameters = settings();
        return contracts.findAll().stream()
                .collect(Collectors.groupingBy(
                        EmploymentContract::getEmployeeId,
                        Collectors.mapping(
                                contract -> new CostPeriod(
                                        contract.getStartsOn(),
                                        contract.getEndsOn(),
                                        cost(contract, byId, parameters).hourlyCost()),
                                Collectors.toList())));
    }

    @Override
    public Map<UUID, List<PayTerms>> terms() {
        Map<UUID, LaborAgreement> byId =
                agreements.findAll().stream().collect(Collectors.toMap(LaborAgreement::getId, Function.identity()));
        Map<UUID, List<EmploymentContract>> byPerson = contracts.findAll().stream()
                .filter(contract -> contract.getAgreementId() != null)
                .sorted(Comparator.comparing(EmploymentContract::getStartsOn))
                .collect(Collectors.groupingBy(EmploymentContract::getEmployeeId));
        Map<UUID, List<PayTerms>> result = new HashMap<>();
        byPerson.forEach((person, all) -> result.put(
                person,
                all.stream()
                        .map(contract -> toTerms(
                                contract,
                                byId.get(contract.getAgreementId()),
                                all.getFirst().getStartsOn()))
                        .toList()));
        return result;
    }

    private static PayTerms toTerms(EmploymentContract contract, LaborAgreement agreement, LocalDate hiredOn) {
        return new PayTerms(
                contract.getStartsOn(),
                contract.getEndsOn(),
                agreement.getId(),
                agreement.getName(),
                contract.getLevel(),
                agreement.getTerms().getMonthsPerYear(),
                agreement.getTerms().getHourlyDivisor(),
                contract.getPartTimePercent(),
                contract.getBasePay(),
                contract.getSeniorityPay(),
                contract.getSuperminimum(),
                seniority(contract, agreement, hiredOn));
    }

    private static @Nullable SeniorityTerms seniority(
            EmploymentContract contract, LaborAgreement agreement, LocalDate hiredOn) {
        BigDecimal amount = agreement.getStepAmounts().get(contract.getLevel());
        Integer everyMonths = agreement.getSeniorityMonths();
        Integer maxSteps = agreement.getSeniorityMaxSteps();
        if (amount == null || everyMonths == null || maxSteps == null) {
            return null;
        }
        LocalDate since = contract.getSeniorityFrom();
        return new SeniorityTerms(since == null ? hiredOn : since, everyMonths, maxSteps, amount);
    }

    @Override
    public CostSettingsDto settings() {
        return toDto(currentSettings());
    }

    @Override
    @Transactional
    public CostSettingsDto updateSettings(CostSettingsDto request) {
        CostSettings current = currentSettings();
        current.update(request.contributionPercent(), request.severanceDivisor(), request.holidayHours());
        activities.record("LABOR_COST_SETTINGS_CHANGED", "Parametri del costo del lavoro modificati");
        return toDto(settings.save(current));
    }

    private static Optional<PayAlertResponse> alert(
            Employee employee, EmploymentContract contract, LaborAgreement agreement, LocalDate today) {
        String level = contract.getLevel();
        Optional<AgreementMinimum> below = agreement
                .minimumOn(level, today)
                .filter(minimum -> minimum.getAmount().compareTo(contract.getBasePay()) > 0);
        boolean upcoming = below.isEmpty();
        return below.or(() -> agreement
                        .nextMinimum(level, today)
                        .filter(minimum -> contract.isActiveOn(minimum.getValidFrom()))
                        .filter(minimum -> minimum.getAmount().compareTo(contract.getBasePay()) > 0))
                .map(minimum -> new PayAlertResponse(
                        employee.getId(),
                        employee.fullName(),
                        agreement.getName(),
                        level,
                        contract.getBasePay(),
                        minimum.getAmount(),
                        minimum.getValidFrom(),
                        upcoming));
    }

    private void apply(Employee employee, EmploymentContract contract, ContractRequest request) {
        contracts.findByEmployeeIdOrderByStartsOnDesc(employee.getId()).stream()
                .filter(other -> !other.equals(contract) && other.overlaps(request.startsOn(), request.endsOn()))
                .findFirst()
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            WorkforceErrorCode.CONTRACT_OVERLAP,
                            "Nello stesso periodo c'e' gia' il contratto che parte il "
                                    + DAY.format(other.getStartsOn()));
                });
        contract.period(request.startsOn(), request.endsOn());
        contract.countSeniorityFrom(request.seniorityFrom());
        if (employee.getKind() == EmployeeKind.EXTERNAL) {
            contract.dailyRate(required(request.dailyRate(), "la tariffa giornaliera"));
            return;
        }
        LaborAgreement agreement = agreements
                .findById(required(request.agreementId(), "il contratto nazionale"))
                .orElseThrow(() -> invalid("Il contratto nazionale scelto non esiste"));
        String level = required(request.level(), "il livello");
        if (!agreement.hasLevel(level)) {
            throw invalid("Il livello " + level + " non esiste in " + agreement.getName());
        }
        contract.salary(
                agreement.getId(),
                level,
                request.partTimePercent() == null ? FULL_TIME : request.partTimePercent(),
                required(request.basePay(), "la paga base"),
                request.seniorityPay() == null ? BigDecimal.ZERO : request.seniorityPay(),
                request.superminimum() == null ? BigDecimal.ZERO : request.superminimum());
    }

    private static <T> T required(@Nullable T value, String what) {
        if (value == null) {
            throw invalid("Manca " + what);
        }
        return value;
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(WorkforceErrorCode.INVALID_CONTRACT, message);
    }

    private PaySheetResponse toSheet(Employee employee) {
        LocalDate today = today();
        List<EmploymentContract> all = contracts.findByEmployeeIdOrderByStartsOnDesc(employee.getId());
        Map<UUID, LaborAgreement> byId = agreements
                .findAllById(all.stream()
                        .map(EmploymentContract::getAgreementId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList())
                .stream()
                .collect(Collectors.toMap(LaborAgreement::getId, Function.identity()));
        LaborCost cost = all.stream()
                .filter(contract -> contract.isActiveOn(today))
                .findFirst()
                .map(contract -> cost(contract, byId, settings()))
                .orElse(null);
        return new PaySheetResponse(
                all.stream()
                        .map(contract ->
                                toResponse(contract, byId, all.getLast().getStartsOn(), today))
                        .toList(),
                cost);
    }

    private static LaborCost cost(
            EmploymentContract contract, Map<UUID, LaborAgreement> byId, CostSettingsDto parameters) {
        BigDecimal dailyRate = contract.getDailyRate();
        if (dailyRate != null) {
            return LaborCosts.ofExternal(dailyRate);
        }
        Terms terms = byId.get(contract.getAgreementId()).getTerms();
        BigDecimal monthly =
                contract.getBasePay().add(contract.getSeniorityPay()).add(contract.getSuperminimum());
        return LaborCosts.ofEmployee(
                new LaborCosts.Pay(monthly, contract.getPartTimePercent()),
                new LaborCosts.Year(
                        terms.getMonthsPerYear(),
                        terms.getWeeklyHours(),
                        terms.getLeaveHours(),
                        terms.getPermitHours()),
                parameters);
    }

    private static ContractResponse toResponse(
            EmploymentContract c, Map<UUID, LaborAgreement> byId, LocalDate hiredOn, LocalDate today) {
        SeniorityTerms seniority = c.getAgreementId() == null || !c.isActiveOn(today)
                ? null
                : seniority(c, byId.get(c.getAgreementId()), hiredOn);
        return new ContractResponse(
                c.getId(),
                c.getStartsOn(),
                c.getEndsOn(),
                c.isActiveOn(today),
                c.getAgreementId(),
                c.getAgreementId() == null ? null : byId.get(c.getAgreementId()).getName(),
                c.getLevel(),
                c.getPartTimePercent(),
                c.getBasePay(),
                c.getSeniorityPay(),
                c.getSuperminimum(),
                c.getDailyRate(),
                c.getSeniorityFrom(),
                seniority == null ? null : seniority.on(today, FULL_TIME));
    }

    private Employee find(UUID id) {
        return employees.findById(id).orElseThrow(() -> new ResourceNotFoundException("Persona", id));
    }

    private EmploymentContract findContract(UUID employeeId, UUID contractId) {
        return contracts
                .findById(contractId)
                .filter(contract -> contract.getEmployeeId().equals(employeeId))
                .orElseThrow(() -> new ResourceNotFoundException("Contratto", contractId));
    }

    private CostSettings currentSettings() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(CostSettings::new);
    }

    private static CostSettingsDto toDto(CostSettings s) {
        return new CostSettingsDto(s.getContributionPercent(), s.getSeveranceDivisor(), s.getHolidayHours());
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
