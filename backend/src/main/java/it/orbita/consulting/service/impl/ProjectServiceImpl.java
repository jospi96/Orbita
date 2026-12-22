package it.orbita.consulting.service.impl;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ClientCompanyRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dto.ProjectLineResponse;
import it.orbita.consulting.dto.ProjectRequest;
import it.orbita.consulting.dto.ProjectResponse;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.Offer;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.service.ProjectService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class ProjectServiceImpl implements ProjectService {

    private static final String ACTIVITY = "CONSULTING_PROJECT_CHANGED";

    private final ProjectRepository projects;
    private final ClientCompanyRepository clients;
    private final ConsultantServiceImpl consultants;
    private final ConsultingNumberServiceImpl numbers;
    private final ActivityLog activities;

    ProjectServiceImpl(
            ProjectRepository projects,
            ClientCompanyRepository clients,
            ConsultantServiceImpl consultants,
            ConsultingNumberServiceImpl numbers,
            ActivityLog activities) {
        this.projects = projects;
        this.clients = clients;
        this.consultants = consultants;
        this.numbers = numbers;
        this.activities = activities;
    }

    @Override
    public List<ProjectResponse> list() {
        Map<UUID, String> people = consultants.names();
        Map<UUID, String> companies =
                clients.findAll().stream().collect(Collectors.toMap(ClientCompany::getId, ClientCompany::getName));
        return projects.findAllWithLines().stream()
                .map(project -> toResponse(project, companies.get(project.getClientId()), people))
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
                offer.getClientId(), null, offer.getTitle(), null, offer.getStartsOn(), offer.getEndsOn(), null));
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
                                offer.getEndsOn())))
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

    private static void apply(Project project, ProjectRequest request, Map<UUID, String> people) {
        ConsultantServiceImpl.require(people, request.managerId(), ConsultingErrorCode.INVALID_PROJECT);
        request.lines()
                .forEach(line ->
                        ConsultantServiceImpl.require(people, line.employeeId(), ConsultingErrorCode.INVALID_PROJECT));
        project.update(new Project.Details(
                request.clientId(),
                request.managerId(),
                request.title(),
                request.purchaseOrder(),
                request.startsOn(),
                request.endsOn(),
                request.notes()));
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
                                line.endsOn())))
                .toList());
    }

    private Project require(UUID id) {
        return projects.findById(id).orElseThrow(() -> new ResourceNotFoundException("Commessa", id));
    }

    private String clientName(UUID clientId) {
        return clients.findById(clientId)
                .map(ClientCompany::getName)
                .orElseThrow(() -> new ResourceNotFoundException("Azienda cliente", clientId));
    }

    private static ProjectResponse toResponse(Project p, String clientName, Map<UUID, String> people) {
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
                                line.total()))
                        .toList(),
                p.total());
    }

    private static @Nullable String nameOf(Map<UUID, String> people, @Nullable UUID id) {
        return id == null ? null : people.get(id);
    }
}
