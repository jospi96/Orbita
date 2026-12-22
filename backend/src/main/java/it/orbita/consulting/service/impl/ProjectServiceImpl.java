package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ClientCompanyRepository;
import it.orbita.consulting.dao.ClientInvoiceRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.dto.ProjectLineRequest;
import it.orbita.consulting.dto.ProjectLineResponse;
import it.orbita.consulting.dto.ProjectRequest;
import it.orbita.consulting.dto.ProjectResponse;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.ConsultingSettings;
import it.orbita.consulting.entity.Offer;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.model.ProjectStatus;
import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.consulting.service.ProjectService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class ProjectServiceImpl implements ProjectService {

    private static final BigDecimal HUNDRED = new BigDecimal(100);
    private static final String ACTIVITY = "CONSULTING_PROJECT_CHANGED";

    private final ProjectRepository projects;
    private final ClientCompanyRepository clients;
    private final ConsultantServiceImpl consultants;
    private final ConsultingNumberServiceImpl numbers;
    private final TimesheetRepository timesheets;
    private final ClientInvoiceRepository invoices;
    private final ConsultingSettingsServiceImpl settings;
    private final ConsultingScopeServiceImpl scope;
    private final ActivityLog activities;

    ProjectServiceImpl(
            ProjectRepository projects,
            ClientCompanyRepository clients,
            ConsultantServiceImpl consultants,
            ConsultingNumberServiceImpl numbers,
            TimesheetRepository timesheets,
            ClientInvoiceRepository invoices,
            ConsultingSettingsServiceImpl settings,
            ConsultingScopeServiceImpl scope,
            ActivityLog activities) {
        this.projects = projects;
        this.clients = clients;
        this.consultants = consultants;
        this.numbers = numbers;
        this.timesheets = timesheets;
        this.invoices = invoices;
        this.settings = settings;
        this.scope = scope;
        this.activities = activities;
    }

    @Override
    public List<ProjectResponse> list() {
        Map<UUID, String> people = consultants.names();
        Map<UUID, String> companies =
                clients.findAll().stream().collect(Collectors.toMap(ClientCompany::getId, ClientCompany::getName));
        ConsultingScopeServiceImpl.Scope visible = scope.current();
        Usage usage = usage();
        return projects.findAllWithLines().stream()
                .filter(visible::includes)
                .map(project -> toResponse(project, companies.get(project.getClientId()), people, usage))
                .toList();
    }

    @Override
    @Transactional
    public ProjectResponse create(ProjectRequest request) {
        Map<UUID, String> people = consultants.names();
        String client = clientName(request.clientId());
        Project project = new Project(numbers.nextProject(), null);
        apply(project, request, people);
        activities.record(ACTIVITY, "Commessa " + project.getNumber() + " creata");
        return toResponse(projects.saveAndFlush(project), client, people);
    }

    /** La commessa di un'offerta accettata: stesse righe, periodo e tariffe. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void createFrom(Offer offer) {
        Project project = new Project(numbers.nextProject(), offer.getId());
        project.update(new Project.Details(
                offer.getClientId(),
                offer.getManagerId(),
                offer.getTitle(),
                null,
                offer.getStartsOn(),
                offer.getEndsOn(),
                null,
                false));
        project.replaceLines(offer.getLines().stream()
                .map(line -> new Project.LineChange(
                        null,
                        new ProjectLine.Terms(
                                line.getEmployeeId(),
                                line.getDescription(),
                                line.getUnit(),
                                line.getRate(),
                                line.getQuantity(),
                                offer.getStartsOn(),
                                offer.getEndsOn(),
                                null)))
                .toList());
        projects.save(project);
        activities.record(ACTIVITY, "Commessa " + project.getNumber() + " creata dall'offerta " + offer.getNumber());
    }

    @Override
    @Transactional
    public ProjectResponse update(UUID id, ProjectRequest request) {
        Map<UUID, String> people = consultants.names();
        String client = clientName(request.clientId());
        Project project = require(id);
        requireUntouched(project, request);
        requireNotInvoiced(project, request);
        apply(project, request, people);
        activities.record(ACTIVITY, "Commessa " + project.getNumber() + " modificata");
        return toResponse(projects.saveAndFlush(project), client, people);
    }

    @Override
    @Transactional
    public ProjectResponse close(UUID id) {
        Project project = require(id);
        project.close();
        activities.record(ACTIVITY, "Commessa " + project.getNumber() + " chiusa");
        return toResponse(project, clientName(project.getClientId()), consultants.names());
    }

    @Override
    @Transactional
    public ProjectResponse reopen(UUID id) {
        Project project = require(id);
        project.reopen();
        activities.record(ACTIVITY, "Commessa " + project.getNumber() + " riaperta");
        return toResponse(project, clientName(project.getClientId()), consultants.names());
    }

    /** Di un lavoro in fattura restano fissi il cliente, la riga e il modo di contarlo. */
    private void requireNotInvoiced(Project project, ProjectRequest request) {
        Set<UUID> invoiced = invoices
                .invoiced(project.getLines().stream().map(ProjectLine::getId).toList())
                .stream()
                .map(ClientInvoiceRepository.Work::getLineId)
                .collect(Collectors.toSet());
        if (invoiced.isEmpty()) {
            return;
        }
        if (!project.getClientId().equals(request.clientId())) {
            throw new BusinessRuleException(
                    ConsultingErrorCode.ALREADY_INVOICED,
                    "La commessa ha gia' delle fatture: non puo' passare a un altro cliente");
        }
        for (ProjectLine line : project.getLines()) {
            boolean same = request.lines().stream()
                    .anyMatch(after -> line.getId().equals(after.id()) && line.getUnit() == after.unit());
            if (invoiced.contains(line.getId()) && !same) {
                throw new BusinessRuleException(
                        ConsultingErrorCode.ALREADY_INVOICED,
                        "\"" + line.getDescription()
                                + "\" e' gia' in fattura: non si puo' togliere ne' passare a un'altra unita'");
            }
        }
    }

    /** Una riga con delle ore non si toglie e non passa a un'altra persona. */
    private void requireUntouched(Project project, ProjectRequest request) {
        Map<UUID, ProjectLineRequest> kept = request.lines().stream()
                .filter(line -> line.id() != null)
                .collect(Collectors.toMap(ProjectLineRequest::id, Function.identity(), (first, second) -> first));
        List<ProjectLine> changed = project.getLines().stream()
                .filter(line -> {
                    ProjectLineRequest after = kept.get(line.getId());
                    return after == null || !Objects.equals(after.employeeId(), line.getEmployeeId());
                })
                .toList();
        if (changed.isEmpty()) {
            return;
        }
        List<UUID> used =
                timesheets.usedLines(changed.stream().map(ProjectLine::getId).toList());
        changed.stream().filter(line -> used.contains(line.getId())).findFirst().ifPresent(line -> {
            throw new BusinessRuleException(
                    ConsultingErrorCode.PROJECT_LINE_USED,
                    "Su \"" + line.getDescription()
                            + "\" ci sono gia' delle ore: non si puo' togliere ne' passare a un'altra persona."
                            + " Metti una data di fine e aggiungi una riga nuova");
        });
    }

    private void apply(Project project, ProjectRequest request, Map<UUID, String> people) {
        ConsultantServiceImpl.require(people, request.managerId(), ConsultingErrorCode.INVALID_PROJECT);
        request.lines()
                .forEach(line ->
                        ConsultantServiceImpl.require(people, line.employeeId(), ConsultingErrorCode.INVALID_PROJECT));
        project.update(new Project.Details(
                request.clientId(),
                scope.current().manager(request.managerId()),
                request.title(),
                request.purchaseOrder(),
                request.startsOn(),
                request.endsOn(),
                request.notes(),
                request.confirmHours()));
        project.replaceLines(request.lines().stream()
                .map(line -> new Project.LineChange(
                        line.id(),
                        new ProjectLine.Terms(
                                line.employeeId(),
                                line.description(),
                                line.unit(),
                                line.rate(),
                                line.budget(),
                                line.startsOn(),
                                line.endsOn(),
                                line.allocationPercent())))
                .toList());
    }

    private Project require(UUID id) {
        return projects.findById(id)
                .filter(scope.current()::includes)
                .orElseThrow(() -> new ResourceNotFoundException("Commessa", id));
    }

    private String clientName(UUID clientId) {
        return clients.findById(clientId)
                .map(ClientCompany::getName)
                .orElseThrow(() -> new ResourceNotFoundException("Azienda cliente", clientId));
    }

    /** Ore usate per riga e come confrontarle con il budget. */
    private record Usage(Map<UUID, BigDecimal> hours, BigDecimal hoursPerDay, int alertPercent) {

        BigDecimal of(ProjectLine line) {
            return hours.getOrDefault(line.getId(), BigDecimal.ZERO);
        }

        @Nullable
        BigDecimal inUnits(ProjectLine line) {
            return switch (line.getUnit()) {
                case HOUR -> of(line);
                case DAY -> of(line).divide(hoursPerDay, 2, RoundingMode.HALF_UP);
                case MONTH, FIXED -> null;
            };
        }

        boolean nearlyOver(ProjectLine line) {
            BigDecimal used = inUnits(line);
            return used != null
                    && used.signum() > 0
                    && used.multiply(HUNDRED).compareTo(line.getBudget().multiply(BigDecimal.valueOf(alertPercent)))
                            >= 0;
        }
    }

    private Usage usage() {
        ConsultingSettings current = settings.current();
        return new Usage(
                timesheets.hoursByLine(List.of(TimesheetStatus.SUBMITTED, TimesheetStatus.APPROVED)).stream()
                        .collect(Collectors.toMap(
                                TimesheetRepository.LineHours::getLineId, TimesheetRepository.LineHours::getHours)),
                current.getHoursPerDay(),
                current.getBudgetAlertPercent());
    }

    private ProjectResponse toResponse(Project p, String clientName, Map<UUID, String> people) {
        return toResponse(p, clientName, people, usage());
    }

    private static ProjectResponse toResponse(Project p, String clientName, Map<UUID, String> people, Usage usage) {
        return new ProjectResponse(
                p.getId(),
                p.getNumber(),
                p.getStatus(),
                p.getClientId(),
                clientName,
                p.getOfferId(),
                p.getManagerId(),
                nameOf(people, p.getManagerId()),
                p.getTitle(),
                p.getPurchaseOrder(),
                p.getStartsOn(),
                p.getEndsOn(),
                p.getNotes(),
                p.isConfirmHours(),
                p.getLines().stream()
                        .map(line -> new ProjectLineResponse(
                                line.getId(),
                                line.getEmployeeId(),
                                nameOf(people, line.getEmployeeId()),
                                line.getDescription(),
                                line.getUnit(),
                                line.getRate(),
                                line.getBudget(),
                                line.getStartsOn(),
                                line.getEndsOn(),
                                line.getAllocationPercent(),
                                line.total(),
                                usage.of(line),
                                usage.inUnits(line)))
                        .toList(),
                p.total(),
                p.getStatus() == ProjectStatus.ACTIVE && p.getLines().stream().anyMatch(usage::nearlyOver));
    }

    private static @Nullable String nameOf(Map<UUID, String> people, @Nullable UUID id) {
        return id == null ? null : people.get(id);
    }
}
