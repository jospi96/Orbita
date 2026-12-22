package it.orbita.consulting.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ClientCompanyRepository;
import it.orbita.consulting.dao.OfferRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dto.OfferFile;
import it.orbita.consulting.dto.OfferLineResponse;
import it.orbita.consulting.dto.OfferOutcomeRequest;
import it.orbita.consulting.dto.OfferRequest;
import it.orbita.consulting.dto.OfferResponse;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.Offer;
import it.orbita.consulting.entity.OfferLine;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.service.OfferService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.util.RandomCodes;

@Service
@Transactional(readOnly = true)
class OfferServiceImpl implements OfferService {

    private static final String ACTIVITY = "CONSULTING_OFFER_CHANGED";

    private final OfferRepository offers;
    private final ProjectRepository projects;
    private final ClientCompanyRepository companies;
    private final ClientCompanyServiceImpl clients;
    private final ConsultantServiceImpl consultants;
    private final ProjectServiceImpl projectService;
    private final ConsultingNumberServiceImpl numbers;
    private final ConsultingScopeServiceImpl scope;
    private final OfferMailServiceImpl mails;
    private final ActivityLog activities;
    private final Clock clock;

    OfferServiceImpl(
            OfferRepository offers,
            ProjectRepository projects,
            ClientCompanyRepository companies,
            ClientCompanyServiceImpl clients,
            ConsultantServiceImpl consultants,
            ProjectServiceImpl projectService,
            ConsultingNumberServiceImpl numbers,
            ConsultingScopeServiceImpl scope,
            OfferMailServiceImpl mails,
            ActivityLog activities,
            Clock clock) {
        this.offers = offers;
        this.projects = projects;
        this.companies = companies;
        this.clients = clients;
        this.consultants = consultants;
        this.projectService = projectService;
        this.numbers = numbers;
        this.scope = scope;
        this.mails = mails;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public List<OfferResponse> list() {
        Map<UUID, String> names =
                companies.findAll().stream().collect(Collectors.toMap(ClientCompany::getId, ClientCompany::getName));
        Map<UUID, UUID> created = projects.findAll().stream()
                .filter(project -> project.getOfferId() != null)
                .collect(Collectors.toMap(Project::getOfferId, Project::getId));
        ConsultingScopeServiceImpl.Scope visible = scope.current();
        return offers.findAllWithLines().stream()
                .filter(visible::includes)
                .map(offer -> toResponse(offer, names.get(offer.getClientId()), created.get(offer.getId())))
                .toList();
    }

    @Override
    public OfferResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Override
    @Transactional
    public OfferResponse create(OfferRequest request) {
        Offer.Content content = content(request);
        Offer offer = offers.save(new Offer(numbers.nextOffer(), RandomCodes.secret(), content));
        activities.record(ACTIVITY, "Offerta " + offer.getNumber() + " creata");
        return toResponse(offer);
    }

    @Override
    @Transactional
    public OfferResponse update(UUID id, OfferRequest request) {
        Offer.Content content = content(request);
        Offer offer = lock(id);
        offer.update(content);
        activities.record(ACTIVITY, "Offerta " + offer.getNumber() + " modificata");
        return toResponse(offer);
    }

    @Override
    @Transactional
    public OfferResponse send(UUID id) {
        Offer offer = lock(id);
        offer.send(mails.today(), clock.instant());
        mails.toClient(offer);
        activities.record(ACTIVITY, "Offerta " + offer.getNumber() + " mandata a " + offer.getContactEmail());
        return toResponse(offer);
    }

    @Override
    @Transactional
    public OfferResponse recordOutcome(UUID id, OfferOutcomeRequest request) {
        Offer offer = lock(id);
        // Resta scritto chi l'ha registrata: la risposta non e' arrivata dal link.
        String by = "Registrata da " + CurrentUser.displayName().orElse("un utente");
        answer(offer, request.accepted(), by, request.reason());
        return toResponse(offer);
    }

    /** Risposta del cliente, dal link o registrata a mano; un'accettazione crea la commessa. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void answer(Offer offer, boolean accepted, String by, @Nullable String reason) {
        if (accepted) {
            offer.accept(by, clock.instant());
            projectService.createFrom(offer);
        } else {
            offer.decline(by, reason, clock.instant());
        }
        activities.record(
                ACTIVITY, "Offerta " + offer.getNumber() + (accepted ? " accettata" : " rifiutata") + ": " + by);
    }

    @Override
    @Transactional
    public OfferResponse cancel(UUID id) {
        Offer offer = lock(id);
        offer.cancel();
        activities.record(ACTIVITY, "Offerta " + offer.getNumber() + " annullata");
        return toResponse(offer);
    }

    @Override
    public OfferFile pdf(UUID id) {
        return mails.pdf(find(id));
    }

    private Offer find(UUID id) {
        return offers.findById(id)
                .filter(scope.current()::includes)
                .orElseThrow(() -> new ResourceNotFoundException("Offerta", id));
    }

    private Offer lock(UUID id) {
        return offers.lockById(id)
                .filter(scope.current()::includes)
                .orElseThrow(() -> new ResourceNotFoundException("Offerta", id));
    }

    private Offer.Content content(OfferRequest request) {
        ClientCompany client = clients.require(request.clientId());
        Map<UUID, String> people = consultants.names();
        List<OfferLine> lines = request.lines().stream()
                .map(line -> new OfferLine(
                        line.employeeId(),
                        ConsultantServiceImpl.require(people, line.employeeId(), ConsultingErrorCode.INVALID_OFFER),
                        line.description(),
                        line.unit(),
                        line.rate(),
                        line.quantity()))
                .toList();
        return new Offer.Content(
                client.getId(),
                ConsultantServiceImpl.requireId(
                        people, scope.current().manager(request.managerId()), ConsultingErrorCode.INVALID_OFFER),
                request.contactName(),
                request.contactEmail(),
                request.title(),
                request.startsOn(),
                request.endsOn(),
                request.validUntil(),
                client.getPaymentDays(),
                client.isEndOfMonth(),
                request.message(),
                request.terms(),
                request.internalNote(),
                lines);
    }

    private OfferResponse toResponse(Offer offer) {
        return toResponse(
                offer,
                clients.require(offer.getClientId()).getName(),
                projects.findByOfferId(offer.getId()).map(Project::getId).orElse(null));
    }

    private OfferResponse toResponse(Offer o, String clientName, @Nullable UUID projectId) {
        return new OfferResponse(
                o.getId(),
                o.getNumber(),
                o.getToken(),
                mails.link(o),
                o.getStatus(),
                o.isExpired(mails.today()),
                o.getClientId(),
                clientName,
                o.getManagerId(),
                o.getContactName(),
                o.getContactEmail(),
                o.getTitle(),
                o.getStartsOn(),
                o.getEndsOn(),
                o.getValidUntil(),
                o.getMessage(),
                o.getTerms(),
                o.getInternalNote(),
                o.getLines().stream()
                        .map(line -> new OfferLineResponse(
                                line.getEmployeeId(),
                                line.getEmployeeName(),
                                line.getDescription(),
                                line.getUnit(),
                                line.getRate(),
                                line.getQuantity(),
                                line.total()))
                        .toList(),
                o.total(),
                o.getSentAt(),
                o.getAnsweredAt(),
                o.getAnsweredBy(),
                o.getDeclineReason(),
                projectId);
    }
}
