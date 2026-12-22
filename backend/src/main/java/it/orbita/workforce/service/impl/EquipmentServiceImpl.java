package it.orbita.workforce.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dto.LoanRequest;
import it.orbita.inventory.dto.LoanStock;
import it.orbita.inventory.dto.LoanedPiece;
import it.orbita.inventory.dto.SerialResponse;
import it.orbita.inventory.service.LoanService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.workforce.dao.AssignedEquipmentRepository;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.EmploymentContractRepository;
import it.orbita.workforce.dao.EquipmentRequestRepository;
import it.orbita.workforce.dao.SoftwareLicenseRepository;
import it.orbita.workforce.dto.AssignedEquipmentResponse;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.EquipmentOverview;
import it.orbita.workforce.dto.GiveBackRequest;
import it.orbita.workforce.dto.HandoverRequest;
import it.orbita.workforce.dto.MyEquipment;
import it.orbita.workforce.entity.AssignedEquipment;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.entity.EmploymentContract;
import it.orbita.workforce.entity.EquipmentRequest;
import it.orbita.workforce.entity.SoftwareLicense;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.EquipmentKind;
import it.orbita.workforce.model.EquipmentRequestStatus;
import it.orbita.workforce.model.ReturnOutcome;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.EquipmentService;

@Service
@Transactional(readOnly = true)
class EquipmentServiceImpl implements EquipmentService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final String ACTIVITY = "EQUIPMENT_CHANGED";
    private static final int HISTORY_MONTHS = 6;

    /** Giorni prima della fine del contratto in cui le dotazioni compaiono fra quelle da ritirare. */
    private static final int LEAVING_DAYS = 30;

    private final AssignedEquipmentRepository equipment;
    private final EquipmentRequestRepository requests;
    private final EmployeeRepository employees;
    private final EmploymentContractRepository contracts;
    private final SoftwareLicenseRepository licenses;
    private final EquipmentRequestServiceImpl requestService;
    private final EquipmentSetupServiceImpl setup;
    private final EmployeeService directory;
    private final TeamServiceImpl team;
    private final LoanService loans;
    private final ActivityLog activities;
    private final Clock clock;

    EquipmentServiceImpl(
            AssignedEquipmentRepository equipment,
            EquipmentRequestRepository requests,
            EmployeeRepository employees,
            EmploymentContractRepository contracts,
            SoftwareLicenseRepository licenses,
            EquipmentRequestServiceImpl requestService,
            EquipmentSetupServiceImpl setup,
            EmployeeService directory,
            TeamServiceImpl team,
            LoanService loans,
            ActivityLog activities,
            Clock clock) {
        this.equipment = equipment;
        this.requests = requests;
        this.employees = employees;
        this.contracts = contracts;
        this.licenses = licenses;
        this.requestService = requestService;
        this.setup = setup;
        this.directory = directory;
        this.team = team;
        this.loans = loans;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public MyEquipment mine() {
        Employee me = team.requireMe();
        return new MyEquipment(
                requestService.of(me),
                toResponses(equipment.findByEmployeeIdAndReturnedOnIsNullOrderByAssignedOnDesc(me.getId())));
    }

    @Override
    @Transactional
    public AssignedEquipmentResponse confirm(UUID id) {
        Employee me = team.requireMe();
        AssignedEquipment piece = equipment
                .findById(id)
                .filter(found -> found.getEmployeeId().equals(me.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Dotazione", id));
        piece.confirm(today());
        activities.record(ACTIVITY, me.fullName() + " conferma di avere ricevuto " + piece.getName());
        return toResponses(List.of(piece)).getFirst();
    }

    @Override
    public EquipmentOverview overview() {
        return new EquipmentOverview(
                requestService.toDeliver(),
                toResponses(equipment.inUseOrReturnedSince(today().minusMonths(HISTORY_MONTHS))));
    }

    @Override
    @Transactional
    public AssignedEquipmentResponse handOver(HandoverRequest request) {
        EquipmentRequestServiceImpl.requireOne(request.variantId(), request.licenseId(), request.description());
        EquipmentRequest asked = request.requestId() == null ? null : approved(request.requestId());
        Employee person = receiver(asked == null ? request.employeeId() : asked.getEmployeeId());
        String reference = asked == null ? newReference() : asked.reference();
        AssignedEquipment.Piece piece = take(request, asked, person, reference);
        if (asked != null) {
            requestService.freeSupply(asked);
            asked.deliver();
        }
        AssignedEquipment given =
                new AssignedEquipment(person.getId(), asked == null ? null : asked.getId(), reference, piece);
        given.handedOver(today(), actor(), request.note());
        equipment.save(given);
        activities.record(ACTIVITY, given.getName() + " consegnato a " + person.fullName());
        team.notify(
                person.getId(),
                "Ti e' stato assegnato: " + given.getName(),
                "Ti e' stato assegnato: " + given.getName()
                        + (given.getSerial() == null ? "" : ", numero di serie " + given.getSerial())
                        + ".\nConferma in Orbita di averlo ricevuto, in Area personale.");
        return toResponses(List.of(given)).getFirst();
    }

    private EquipmentRequest approved(UUID id) {
        EquipmentRequest request =
                requests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Richiesta", id));
        if (request.getStatus() != EquipmentRequestStatus.APPROVED) {
            throw new InvalidStateException(
                    WorkforceErrorCode.EQUIPMENT_REQUEST_STATE, "La richiesta non e' da consegnare");
        }
        return request;
    }

    private Employee receiver(@Nullable UUID employeeId) {
        return Optional.ofNullable(employeeId)
                .flatMap(employees::findById)
                .filter(Employee::isActive)
                .orElseThrow(() -> EquipmentRequestServiceImpl.invalid("Scegli una persona attiva"));
    }

    private static String newReference() {
        return "DOT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private AssignedEquipment.Piece take(
            HandoverRequest request, @Nullable EquipmentRequest asked, Employee person, String reference) {
        if (request.variantId() != null) {
            return takeItem(request, asked, person, reference);
        }
        if (request.licenseId() != null) {
            return takeSeat(request.licenseId(), asked);
        }
        return new AssignedEquipment.Piece(
                EquipmentKind.OTHER, null, null, request.description(), request.serial(), null);
    }

    private AssignedEquipment.Piece takeItem(
            HandoverRequest request, @Nullable EquipmentRequest asked, Employee person, String reference) {
        UUID variantId = request.variantId();
        boolean asAsked = asked != null && variantId.equals(asked.getVariantId());
        LoanStock item = loans.stock(List.of(variantId)).stream()
                .findFirst()
                .orElseThrow(() -> EquipmentRequestServiceImpl.invalid("L'articolo non e' piu' a catalogo"));
        LoanedPiece piece = loans.lend(new LoanRequest(
                variantId,
                request.serialId(),
                asAsked ? asked.dropHold().orElse(null) : null,
                reference,
                "A " + person.fullName()));
        return new AssignedEquipment.Piece(
                EquipmentKind.HARDWARE,
                variantId,
                null,
                item.name(),
                piece.serial() == null ? request.serial() : piece.serial(),
                piece.warehouseId());
    }

    private AssignedEquipment.Piece takeSeat(UUID licenseId, @Nullable EquipmentRequest asked) {
        SoftwareLicense license = setup.lock(licenseId);
        EquipmentSetupServiceImpl.Seats seats = setup.seats(license);
        boolean asAsked = asked != null && licenseId.equals(asked.getLicenseId());
        if (asAsked ? !seats.forRequest() : seats.free() <= 0) {
            throw new BusinessRuleException(
                    WorkforceErrorCode.LICENSE_FULL, license.getName() + ": non ci sono posti liberi");
        }
        return new AssignedEquipment.Piece(EquipmentKind.LICENSE, null, licenseId, license.getName(), null, null);
    }

    @Override
    @Transactional
    public AssignedEquipmentResponse giveBack(UUID id, GiveBackRequest request) {
        AssignedEquipment given =
                equipment.findById(id).orElseThrow(() -> new ResourceNotFoundException("Dotazione", id));
        Employee person = employees.findById(given.getEmployeeId()).orElseThrow();
        given.giveBack(request.outcome(), today(), actor(), request.note());
        if (given.getKind() == EquipmentKind.HARDWARE) {
            LoanedPiece piece = new LoanedPiece(
                    given.getVariantId(), given.getWarehouseId(), given.getSerial(), given.getReference());
            if (request.outcome() == ReturnOutcome.RETURNED) {
                loans.takeBack(piece, "Da " + person.fullName());
            } else {
                loans.writeOff(piece);
            }
        }
        String what = switch (request.outcome()) {
            case RETURNED -> " restituito da ";
            case DAMAGED -> " guasto, era in uso a ";
            case LOST -> " perso, era in uso a ";
        };
        activities.record(ACTIVITY, given.getName() + what + person.fullName());
        return toResponses(List.of(given)).getFirst();
    }

    @Override
    public List<EmployeeSummary> people() {
        return directory.directory().stream().filter(EmployeeSummary::active).toList();
    }

    @Override
    public List<LoanStock> searchItems(@Nullable String query) {
        return loans.search(query);
    }

    @Override
    public List<SerialResponse> freeSerials(UUID variantId) {
        return loans.freeSerials(variantId);
    }

    private List<AssignedEquipmentResponse> toResponses(List<AssignedEquipment> found) {
        Map<UUID, Employee> people =
                employees
                        .findAllById(found.stream()
                                .map(AssignedEquipment::getEmployeeId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(Employee::getId, Function.identity()));
        Map<UUID, Optional<LocalDate>> lastDays =
                people.keySet().stream().collect(Collectors.toMap(Function.identity(), this::lastDay));
        Map<UUID, SoftwareLicense> software = licenses
                .findAllById(found.stream()
                        .map(AssignedEquipment::getLicenseId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList())
                .stream()
                .collect(Collectors.toMap(SoftwareLicense::getId, Function.identity()));
        return found.stream()
                .map(piece -> toResponse(
                        piece,
                        people.get(piece.getEmployeeId()),
                        lastDays.get(piece.getEmployeeId()).orElse(null),
                        piece.getLicenseId() == null ? null : software.get(piece.getLicenseId())))
                .toList();
    }

    /** Ultimo giorno di contratto; vuoto se non ne ha o se e' a tempo indeterminato. */
    private Optional<LocalDate> lastDay(UUID employeeId) {
        List<EmploymentContract> all = contracts.findByEmployeeIdOrderByStartsOnDesc(employeeId);
        return all.isEmpty()
                ? Optional.empty()
                : Optional.ofNullable(all.getFirst().getEndsOn());
    }

    private AssignedEquipmentResponse toResponse(
            AssignedEquipment e, Employee person, @Nullable LocalDate leavesOn, @Nullable SoftwareLicense license) {
        boolean leaving = leavesOn != null && !leavesOn.isAfter(today().plusDays(LEAVING_DAYS));
        return new AssignedEquipmentResponse(
                e.getId(),
                person.getId(),
                person.fullName(),
                e.getKind(),
                e.getName(),
                e.getSerial(),
                license == null ? null : license.getRenewsOn(),
                e.getReference(),
                e.getNote(),
                e.getAssignedOn(),
                e.getAssignedBy(),
                e.getConfirmedOn(),
                leavesOn,
                e.getReturnedOn() == null && (!person.isActive() || leaving),
                e.getReturnedOn(),
                e.getReturnedTo(),
                e.getOutcome(),
                e.getReturnNote());
    }

    private static String actor() {
        return CurrentUser.displayName().orElse("Orbita");
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
