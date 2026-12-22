package it.orbita.agenda.service.impl;

import java.time.Clock;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.AppointmentRepository;
import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.CreateStaffMemberRequest;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.StaffProfileRequest;
import it.orbita.agenda.dto.UpdateOperatorRequest;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.service.StaffMemberService;
import it.orbita.agenda.service.StaffService;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.identity.service.UserService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.service.LocationService;

/** Unisce gli utenti dell'azienda agli operatori dell'agenda. */
@Service
@Transactional(readOnly = true)
class StaffMemberServiceImpl implements StaffMemberService {

    /** Il nome in agenda e' piu' corto di quello dell'account. */
    private static final int MAX_NAME_LENGTH = 100;

    /** Stati di un appuntamento ancora da svolgere. */
    static final Set<AppointmentStatus> UPCOMING = Arrays.stream(AppointmentStatus.values())
            .filter(AppointmentStatus::isActive)
            .collect(Collectors.toUnmodifiableSet());

    private final UserService users;
    private final StaffService staff;
    private final LocationService locations;
    private final AppointmentRepository appointments;
    private final ActivityLog activity;
    private final Clock clock;

    StaffMemberServiceImpl(
            UserService users,
            StaffService staff,
            LocationService locations,
            AppointmentRepository appointments,
            ActivityLog activity,
            Clock clock) {
        this.users = users;
        this.staff = staff;
        this.locations = locations;
        this.appointments = appointments;
        this.activity = activity;
        this.clock = clock;
    }

    @Override
    @Transactional
    public MemberResponse create(CreateStaffMemberRequest request) {
        MemberResponse member = users.addMember(request.user());
        save(member, request.staff());
        return member;
    }

    @Override
    @Transactional
    public OperatorResponse save(UUID userId, StaffProfileRequest request) {
        MemberResponse member = users.listMembers().stream()
                .filter(candidate -> candidate.userId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Membro", userId));
        return save(member, request);
    }

    @Override
    @Transactional
    public void remove(UUID userId) {
        OperatorResponse operator =
                operatorOf(userId).orElseThrow(() -> new ResourceNotFoundException("Operatore", userId));
        if (hasUpcoming(operator)) {
            throw new BusinessRuleException(
                    AgendaErrorCode.OPERATOR_HAS_APPOINTMENTS,
                    "%s ha ancora appuntamenti futuri: spostali o disdicili prima".formatted(operator.displayName()));
        }
        update(operator, operator.bookableOnline(), false);
        activity.record("STAFF_REMOVED", "%s tolto dall'agenda".formatted(operator.displayName()));
    }

    @Override
    @Transactional
    public void onMemberRemoved(UUID userId) {
        operatorOf(userId).ifPresent(operator -> update(operator, false, operator.active() && hasUpcoming(operator)));
    }

    private OperatorResponse save(MemberResponse member, StaffProfileRequest request) {
        List<LocationResponse> chosen =
                request.locationIds().stream().map(locations::get).toList();
        String name = Optional.ofNullable(Strings.trimToNull(request.displayName()))
                .orElseGet(() -> shorten(member.displayName()));
        OperatorResponse operator = operatorOf(member.userId())
                .or(() -> Optional.ofNullable(request.operatorId()).map(this::unlinked))
                .orElseGet(() -> staff.createOperator(new CreateOperatorRequest(
                        name, staff.listAllOperators().size() + 1, request.locationIds(), Set.of())));
        staff.updateOperator(
                operator.id(),
                new UpdateOperatorRequest(
                        name,
                        operator.priority(),
                        request.bookableOnline(),
                        true,
                        request.locationIds(),
                        request.color(),
                        member.userId()));
        OperatorResponse saved = staff.replaceSkills(operator.id(), request.skillIds());
        if (request.shiftsFromOpeningHours()) {
            addShifts(operator.id(), chosen);
        }
        activity.record("STAFF_SAVED", "Dati in agenda di %s salvati".formatted(name));
        return saved;
    }

    private void addShifts(UUID operatorId, List<LocationResponse> chosen) {
        if (chosen.size() != 1) {
            throw new BusinessRuleException("Con piu' sedi i turni vanno inseriti a mano, sede per sede");
        }
        if (!staff.listShifts(operatorId).isEmpty()) {
            return;
        }
        LocationResponse location = chosen.getFirst();
        location.openingHours()
                .forEach(hours -> staff.addWeeklyShift(
                        operatorId,
                        new WorkShiftRequest(location.id(), hours.dayOfWeek(), hours.opensAt(), hours.closesAt())));
    }

    /** L'operatore dell'utente; se in passato ne sono stati collegati piu' d'uno, quello attivo. */
    private Optional<OperatorResponse> operatorOf(UUID userId) {
        return staff.listAllOperators().stream()
                .filter(operator -> userId.equals(operator.userId()))
                .max(Comparator.comparing(OperatorResponse::active));
    }

    private OperatorResponse unlinked(UUID operatorId) {
        OperatorResponse operator = staff.get(operatorId);
        if (operator.userId() != null) {
            throw new BusinessRuleException("L'operatore e' gia' collegato a un altro utente");
        }
        return operator;
    }

    private void update(OperatorResponse operator, boolean bookableOnline, boolean active) {
        staff.updateOperator(
                operator.id(),
                new UpdateOperatorRequest(
                        operator.displayName(),
                        operator.priority(),
                        bookableOnline,
                        active,
                        operator.locationIds(),
                        operator.color(),
                        operator.userId()));
    }

    private boolean hasUpcoming(OperatorResponse operator) {
        return appointments.existsByOperatorIdAndStatusInAndEndsAtAfter(operator.id(), UPCOMING, clock.instant());
    }

    private static String shorten(String name) {
        return name.length() <= MAX_NAME_LENGTH ? name : name.substring(0, MAX_NAME_LENGTH);
    }
}
