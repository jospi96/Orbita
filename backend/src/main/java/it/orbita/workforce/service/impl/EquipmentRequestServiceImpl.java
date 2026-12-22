package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.identity.model.Permission;
import it.orbita.inventory.dto.LoanStock;
import it.orbita.inventory.dto.SpecialOrderRequest;
import it.orbita.inventory.service.LoanService;
import it.orbita.inventory.service.SpecialOrderService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.EquipmentRequestRepository;
import it.orbita.workforce.dao.SoftwareLicenseRepository;
import it.orbita.workforce.dto.EquipmentDecisionRequest;
import it.orbita.workforce.dto.EquipmentOption;
import it.orbita.workforce.dto.EquipmentRequestResponse;
import it.orbita.workforce.dto.NewEquipmentRequest;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.entity.EquipmentRequest;
import it.orbita.workforce.entity.SoftwareLicense;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.EquipmentKind;
import it.orbita.workforce.model.EquipmentRequestStatus;
import it.orbita.workforce.service.EquipmentRequestService;

@Service
@Transactional(readOnly = true)
class EquipmentRequestServiceImpl implements EquipmentRequestService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final String ACTIVITY = "EQUIPMENT_REQUEST_CHANGED";

    private final EquipmentRequestRepository requests;
    private final EmployeeRepository employees;
    private final SoftwareLicenseRepository licenses;
    private final EquipmentSetupServiceImpl setup;
    private final TeamServiceImpl team;
    private final LoanService loans;
    private final SpecialOrderService specialOrders;
    private final TenantTransactions transactions;
    private final ActivityLog activities;
    private final Clock clock;

    EquipmentRequestServiceImpl(
            EquipmentRequestRepository requests,
            EmployeeRepository employees,
            SoftwareLicenseRepository licenses,
            EquipmentSetupServiceImpl setup,
            TeamServiceImpl team,
            LoanService loans,
            SpecialOrderService specialOrders,
            TenantTransactions transactions,
            ActivityLog activities,
            Clock clock) {
        this.requests = requests;
        this.employees = employees;
        this.licenses = licenses;
        this.setup = setup;
        this.team = team;
        this.loans = loans;
        this.specialOrders = specialOrders;
        this.transactions = transactions;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public List<EquipmentOption> options() {
        Stream<EquipmentOption> hardware = setup.catalog().stream()
                .filter(LoanStock::active)
                .map(item -> new EquipmentOption(
                        item.variantId(), EquipmentKind.HARDWARE, item.name(), item.free() == null || item.free() > 0));
        Stream<EquipmentOption> software = licenses.findAllByOrderByNameAsc().stream()
                .filter(SoftwareLicense::isActive)
                .map(license -> new EquipmentOption(
                        license.getId(),
                        EquipmentKind.LICENSE,
                        license.getName(),
                        setup.seats(license).free() > 0));
        return Stream.concat(hardware, software).toList();
    }

    @Override
    @Transactional
    public EquipmentRequestResponse request(NewEquipmentRequest request) {
        Employee me = team.requireMe();
        EquipmentRequest saved =
                requests.save(new EquipmentRequest(me.getId(), subject(request), request.motive(), request.urgency()));
        String what = me.fullName() + " chiede " + saved.getName();
        activities.record(ACTIVITY, what);
        team.notifyApprovers(
                me.getId(),
                what,
                what + ".\nMotivo: " + saved.getMotive() + "\nPuoi rispondere in Orbita, in Approvazioni.");
        return own(saved, me);
    }

    private EquipmentRequest.Subject subject(NewEquipmentRequest request) {
        requireOne(request.variantId(), request.licenseId(), request.description());
        if (request.variantId() != null) {
            LoanStock item = setup.catalog().stream()
                    .filter(candidate ->
                            candidate.active() && candidate.variantId().equals(request.variantId()))
                    .findFirst()
                    .orElseThrow(() -> invalid("Questo articolo non si puo' piu' chiedere: scegline un altro"));
            return new EquipmentRequest.Subject(
                    EquipmentKind.HARDWARE, item.variantId(), null, item.name(), item.cost());
        }
        if (request.licenseId() != null) {
            SoftwareLicense license = licenses.findById(request.licenseId())
                    .filter(SoftwareLicense::isActive)
                    .orElseThrow(() -> invalid("Questa licenza non si puo' piu' chiedere: scegline un'altra"));
            return new EquipmentRequest.Subject(
                    EquipmentKind.LICENSE, null, license.getId(), license.getName(), license.getSeatCost());
        }
        return new EquipmentRequest.Subject(
                EquipmentKind.OTHER, null, null, request.description(), request.estimatedCost());
    }

    static void requireOne(@Nullable UUID variantId, @Nullable UUID licenseId, @Nullable String description) {
        long given = Stream.of(variantId, licenseId, Strings.trimToNull(description))
                .filter(Objects::nonNull)
                .count();
        if (given != 1) {
            throw invalid("Indica un articolo, una licenza oppure una descrizione");
        }
    }

    static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(WorkforceErrorCode.INVALID_EQUIPMENT, message);
    }

    @Override
    @Transactional
    public EquipmentRequestResponse withdraw(UUID id) {
        Employee me = team.requireMe();
        EquipmentRequest request = requests.findById(id)
                .filter(found -> found.getEmployeeId().equals(me.getId()))
                .orElseThrow(() -> notFound(id));
        request.cancel(me.fullName(), null, clock.instant());
        freeSupply(request);
        activities.record(ACTIVITY, me.fullName() + " ha ritirato la richiesta di " + request.getName());
        return own(request, me);
    }

    @Override
    public List<EquipmentRequestResponse> toDecide() {
        Set<UUID> group = team.approvable();
        List<EquipmentRequest> found = requests
                .findByStatusInOrderByCreatedAtAsc(
                        List.of(EquipmentRequestStatus.PENDING, EquipmentRequestStatus.ESCALATED))
                .stream()
                .filter(request -> group.contains(request.getEmployeeId()) || decidable(request, group))
                .toList();
        Map<UUID, Employee> people = people(found);
        return found.stream()
                .map(request ->
                        toResponse(request, people.get(request.getEmployeeId()), false, decidable(request, group)))
                .toList();
    }

    private boolean decidable(EquipmentRequest request, Set<UUID> group) {
        return switch (request.getStatus()) {
            case PENDING -> group.contains(request.getEmployeeId());
            case ESCALATED -> authorizer() && !team.answersToSomeone(request.getEmployeeId());
            default -> false;
        };
    }

    private static boolean authorizer() {
        return CurrentUser.hasAuthority(Permission.EQUIPMENT_AUTHORIZE.name());
    }

    @Override
    @Transactional
    public EquipmentRequestResponse decide(UUID id, EquipmentDecisionRequest decision) {
        Set<UUID> group = team.approvable();
        EquipmentRequest request = requests.findById(id)
                .filter(found -> group.contains(found.getEmployeeId()) || decidable(found, group))
                .orElseThrow(() -> notFound(id));
        if (request.getStatus() == EquipmentRequestStatus.ESCALATED && !decidable(request, group)) {
            throw new InvalidStateException(
                    WorkforceErrorCode.EQUIPMENT_REQUEST_STATE, "La spesa supera il limite: decide l'amministratore");
        }
        Employee person = employees.findById(request.getEmployeeId()).orElseThrow();
        if (!decision.approved()) {
            request.reject(actor(), decision.reason(), clock.instant());
            return tell(request, person, "rifiutata");
        }
        estimate(request, decision.estimatedCost());
        if (needsAuthorization(request)) {
            request.escalate(actor());
            String what =
                    "La richiesta di " + person.fullName() + " (" + request.getName() + ") supera il limite di spesa";
            activities.record(ACTIVITY, what);
            team.notifyAdmins(
                    person.getId(),
                    what,
                    what + ".\n" + actor() + " ha detto si'. Manca il tuo via libera, in Approvazioni.");
            return toResponse(request, person, false, decidable(request, group));
        }
        request.approve(actor(), clock.instant());
        supply(request);
        return tell(request, person, "approvata");
    }

    /** La spesa la indica chi approva solo quando Orbita non la conosce da magazzino o licenza. */
    private static void estimate(EquipmentRequest request, @Nullable BigDecimal cost) {
        if (cost != null && (request.getKind() == EquipmentKind.OTHER || request.getEstimatedCost() == null)) {
            request.estimate(cost);
        }
        if (request.getEstimatedCost() == null && request.getKind() != EquipmentKind.LICENSE) {
            throw new BusinessRuleException(
                    WorkforceErrorCode.EQUIPMENT_COST_REQUIRED, "Indica la spesa prevista per approvare");
        }
    }

    private boolean needsAuthorization(EquipmentRequest request) {
        return request.getStatus() == EquipmentRequestStatus.PENDING
                && request.getKind() != EquipmentKind.LICENSE
                && setup.current().exceedsLimit(request.getEstimatedCost())
                && !authorizer();
    }

    /** Mette da parte quello che c'e' e chiede di comprare quello che manca. */
    private void supply(EquipmentRequest request) {
        switch (request.getKind()) {
            case HARDWARE -> {
                if (!hold(request)) {
                    request.ordered(loans.order(request.getVariantId(), request.reference()));
                }
            }
            case LICENSE -> {
                // La richiesta appena approvata conta gia' fra i posti impegnati.
                requests.saveAndFlush(request);
                if (setup.seats(setup.lock(request.getLicenseId())).free() < 0) {
                    toBuy(request, request.getName() + ", un posto in piu'");
                }
            }
            default -> toBuy(request, request.getName());
        }
    }

    private boolean hold(EquipmentRequest request) {
        Optional<UUID> held = loans.hold(request.getVariantId(), request.reference());
        held.ifPresent(request::hold);
        return held.isPresent();
    }

    private void toBuy(EquipmentRequest request, String description) {
        specialOrders.request(
                request.reference(),
                List.of(new SpecialOrderRequest(null, description, 1, request.getEstimatedCost())));
        request.ordered("Da ordinare, nel riordino del magazzino");
    }

    @Override
    @Transactional
    public EquipmentRequestResponse cancel(UUID id, @Nullable String reason) {
        EquipmentRequest request = requests.findById(id)
                .filter(found -> found.getStatus() == EquipmentRequestStatus.APPROVED)
                .orElseThrow(() -> notFound(id));
        request.cancel(actor(), reason, clock.instant());
        freeSupply(request);
        return tell(request, employees.findById(request.getEmployeeId()).orElseThrow(), "annullata");
    }

    /** Rilascia il pezzo e toglie dal riordino quello che non e' ancora stato ordinato. */
    void freeSupply(EquipmentRequest request) {
        request.dropHold().ifPresent(loans::release);
        specialOrders.withdraw(request.reference());
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void restocked(UUID tenantId, UUID variantId) {
        transactions.inTenant(tenantId, () -> {
            for (EquipmentRequest request : requests.findByVariantIdAndStatusAndHoldIdIsNullOrderByCreatedAtAsc(
                    variantId, EquipmentRequestStatus.APPROVED)) {
                if (!hold(request)) {
                    break;
                }
                specialOrders.withdraw(request.reference());
            }
            return null;
        });
    }

    private EquipmentRequestResponse tell(EquipmentRequest request, Employee person, String outcome) {
        String subject = "Richiesta di " + request.getName() + " " + outcome;
        activities.record(ACTIVITY, subject + " per " + person.fullName());
        String reason = request.getReason();
        team.notify(
                person.getId(),
                subject,
                subject + " da " + actor() + "." + (reason == null ? "" : "\nMotivo: " + reason));
        return toResponse(request, person, false, false);
    }

    /** Le richieste approvate, le piu' urgenti prima. */
    List<EquipmentRequestResponse> toDeliver() {
        List<EquipmentRequest> found =
                requests.findByStatusInOrderByCreatedAtAsc(List.of(EquipmentRequestStatus.APPROVED));
        Map<UUID, Employee> people = people(found);
        return found.stream()
                .sorted(Comparator.comparing(EquipmentRequest::getUrgency).reversed())
                .map(request -> toResponse(request, people.get(request.getEmployeeId()), false, false))
                .toList();
    }

    List<EquipmentRequestResponse> of(Employee me) {
        return requests.findByEmployeeIdOrderByCreatedAtDesc(me.getId()).stream()
                .map(request -> own(request, me))
                .toList();
    }

    private Map<UUID, Employee> people(List<EquipmentRequest> found) {
        return employees
                .findAllById(found.stream()
                        .map(EquipmentRequest::getEmployeeId)
                        .distinct()
                        .toList())
                .stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
    }

    private EquipmentRequestResponse own(EquipmentRequest request, Employee me) {
        return toResponse(request, me, true, false);
    }

    private EquipmentRequestResponse toResponse(EquipmentRequest r, Employee person, boolean own, boolean decidable) {
        return new EquipmentRequestResponse(
                r.getId(),
                person.getId(),
                person.fullName(),
                r.getKind(),
                r.getVariantId(),
                r.getLicenseId(),
                r.getName(),
                r.getMotive(),
                r.getUrgency(),
                own ? null : r.getEstimatedCost(),
                LocalDate.ofInstant(r.getCreatedAt() == null ? clock.instant() : r.getCreatedAt(), ZONE),
                r.getStatus(),
                r.getApprovedBy(),
                r.getDecidedBy(),
                r.getReason(),
                own ? null : r.getSupplyNote(),
                ready(r),
                decidable);
    }

    private boolean ready(EquipmentRequest request) {
        if (request.getStatus() != EquipmentRequestStatus.APPROVED) {
            return false;
        }
        return switch (request.getKind()) {
            case HARDWARE -> request.getHoldId() != null;
            case LICENSE ->
                licenses.findById(request.getLicenseId())
                        .map(license -> setup.seats(license).forRequest())
                        .orElse(false);
            case OTHER -> false;
        };
    }

    private static ResourceNotFoundException notFound(UUID id) {
        return new ResourceNotFoundException("Richiesta", id);
    }

    private static String actor() {
        return CurrentUser.displayName().orElse("Orbita");
    }
}
