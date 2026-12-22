package it.orbita.workforce.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.identity.service.UserService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;
import it.orbita.shared.util.TaxIds;
import it.orbita.workforce.dao.AssignedEquipmentRepository;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.EmploymentContractRepository;
import it.orbita.workforce.dto.AccountOption;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.dto.EmployeeResponse;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.service.EmployeeService;

@Service
@Transactional(readOnly = true)
class EmployeeServiceImpl implements EmployeeService {

    private static final String ACTIVITY = "EMPLOYEE_CHANGED";

    private final EmployeeRepository employees;
    private final EmploymentContractRepository contracts;
    private final AssignedEquipmentRepository equipment;
    private final TeamServiceImpl team;
    private final UserService users;
    private final ActivityLog activities;

    EmployeeServiceImpl(
            EmployeeRepository employees,
            EmploymentContractRepository contracts,
            AssignedEquipmentRepository equipment,
            TeamServiceImpl team,
            UserService users,
            ActivityLog activities) {
        this.employees = employees;
        this.contracts = contracts;
        this.equipment = equipment;
        this.team = team;
        this.users = users;
        this.activities = activities;
    }

    @Override
    public List<EmployeeResponse> list() {
        return employees.findAllByOrderByLastNameAscFirstNameAsc().stream()
                .map(EmployeeServiceImpl::toResponse)
                .toList();
    }

    @Override
    public List<EmployeeSummary> directory() {
        return employees.findAllByOrderByLastNameAscFirstNameAsc().stream()
                .map(e -> new EmployeeSummary(e.getId(), e.fullName(), e.getJobTitle(), e.getSkills(), e.isActive()))
                .toList();
    }

    @Override
    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        Employee employee = new Employee(request.kind(), request.firstName(), request.lastName());
        apply(employee, request);
        Employee saved = employees.save(employee);
        activities.record(ACTIVITY, "Scheda di " + saved.fullName() + " creata");
        return toResponse(saved);
    }

    @Override
    @Transactional
    public EmployeeResponse update(UUID id, EmployeeRequest request) {
        Employee employee = employees.findById(id).orElseThrow(() -> new ResourceNotFoundException("Persona", id));
        if (request.kind() != employee.getKind() && contracts.existsByEmployeeId(id)) {
            throw new InvalidStateException(
                    WorkforceErrorCode.KIND_LOCKED,
                    "Con dei contratti registrati non si passa da dipendente a esterno o viceversa");
        }
        boolean wasActive = employee.isActive();
        apply(employee, request);
        activities.record(ACTIVITY, "Scheda di " + employee.fullName() + " modificata");
        if (wasActive && !employee.isActive()) {
            remindEquipment(employee);
        }
        return toResponse(employee);
    }

    /** Chi lascia l'azienda con delle dotazioni: qualcuno deve ritirarle. */
    private void remindEquipment(Employee employee) {
        int inUse = equipment.countByEmployeeIdAndReturnedOnIsNull(employee.getId());
        if (inUse > 0) {
            String what = "Dotazioni da ritirare da " + employee.fullName() + ": " + inUse;
            team.notifyAdmins(employee.getId(), what, what + ".\nL'elenco e' in Orbita, in Dotazioni.");
        }
    }

    @Override
    public List<AccountOption> accounts() {
        return users.listMembers().stream()
                .map(member -> new AccountOption(member.userId(), member.displayName(), member.email()))
                .toList();
    }

    @Override
    @Transactional
    public void unlinkAccount(UUID userId) {
        employees.findByUserId(userId).forEach(employee -> employee.linkAccount(null));
    }

    private void apply(Employee employee, EmployeeRequest request) {
        String taxCode = taxCode(request.taxCode());
        requireUniqueTaxCode(employee, taxCode);
        requireValidManager(employee, request.managerId());
        requireFreeAccount(employee, request.userId());
        employee.rename(request.firstName(), request.lastName());
        employee.update(
                request.kind(),
                new Employee.Details(
                        request.email(),
                        request.phone(),
                        taxCode,
                        request.vatNumber(),
                        request.jobTitle(),
                        request.skills(),
                        request.notes()),
                request.active());
        employee.reportTo(request.managerId());
        employee.linkAccount(request.userId());
    }

    private static @Nullable String taxCode(@Nullable String value) {
        String given = Strings.trimToNull(value);
        if (given == null) {
            return null;
        }
        String normalized = TaxIds.normalize(given);
        if (!TaxIds.isTaxCode(normalized)) {
            throw new DomainValidationException("Il codice fiscale non e' valido");
        }
        return normalized;
    }

    private void requireUniqueTaxCode(Employee employee, @Nullable String taxCode) {
        if (taxCode == null) {
            return;
        }
        employees.findByTaxCode(taxCode).stream()
                .filter(other -> !other.equals(employee))
                .findFirst()
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            WorkforceErrorCode.DUPLICATE_EMPLOYEE,
                            "Il codice fiscale e' gia' nella scheda di " + other.fullName());
                });
    }

    /** Il responsabile esiste e risalendo la catena non si torna alla stessa persona. */
    private void requireValidManager(Employee employee, @Nullable UUID managerId) {
        if (Objects.equals(managerId, employee.getManagerId())) {
            return;
        }
        Set<UUID> seen = new HashSet<>();
        UUID next = managerId;
        while (next != null) {
            if (next.equals(employee.getId()) || !seen.add(next)) {
                throw new BusinessRuleException(
                        WorkforceErrorCode.INVALID_MANAGER, "Una persona non puo' essere responsabile di se stessa");
            }
            next = employees
                    .findById(next)
                    .orElseThrow(() -> new BusinessRuleException(
                            WorkforceErrorCode.INVALID_MANAGER, "Il responsabile scelto non esiste"))
                    .getManagerId();
        }
    }

    private void requireFreeAccount(Employee employee, @Nullable UUID userId) {
        if (userId == null || userId.equals(employee.getUserId())) {
            return;
        }
        if (users.listMembers().stream().noneMatch(member -> member.userId().equals(userId))) {
            throw new BusinessRuleException(
                    WorkforceErrorCode.ACCOUNT_NOT_VALID, "L'account scelto non fa parte di questa azienda");
        }
        employees.findByUserId(userId).stream().findFirst().ifPresent(other -> {
            throw new BusinessRuleException(
                    WorkforceErrorCode.ACCOUNT_NOT_VALID, "L'account e' gia' collegato a " + other.fullName());
        });
    }

    private static EmployeeResponse toResponse(Employee e) {
        return new EmployeeResponse(
                e.getId(),
                e.getKind(),
                e.getFirstName(),
                e.getLastName(),
                e.getEmail(),
                e.getPhone(),
                e.getTaxCode(),
                e.getVatNumber(),
                e.getJobTitle(),
                e.getSkills(),
                e.getManagerId(),
                e.getUserId(),
                e.getNotes(),
                e.isActive());
    }
}
