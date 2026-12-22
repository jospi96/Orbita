package it.orbita.agenda.service.impl;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.OperatorRepository;
import it.orbita.agenda.dao.SkillRepository;
import it.orbita.agenda.dao.WorkShiftRepository;
import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.UpdateOperatorRequest;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.dto.WorkShiftResponse;
import it.orbita.agenda.entity.Operator;
import it.orbita.agenda.entity.Skill;
import it.orbita.agenda.entity.WorkShift;
import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.agenda.mapper.StaffMapper;
import it.orbita.agenda.service.StaffService;
import it.orbita.identity.service.UserService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Operatori, competenze e turni settimanali. */
@Service
@Transactional(readOnly = true)
class StaffServiceImpl implements StaffService {

    private final OperatorRepository operators;
    private final SkillRepository skills;
    private final WorkShiftRepository shifts;
    private final UserService users;
    private final StaffMapper mapper;

    StaffServiceImpl(
            OperatorRepository operators,
            SkillRepository skills,
            WorkShiftRepository shifts,
            UserService users,
            StaffMapper mapper) {
        this.operators = operators;
        this.skills = skills;
        this.shifts = shifts;
        this.users = users;
        this.mapper = mapper;
    }

    @Override
    public List<OperatorResponse> listOperators() {
        return mapper.toOperatorResponses(operators.findByActiveTrueOrderByPriorityAscDisplayNameAsc());
    }

    @Override
    public List<OperatorResponse> listAllOperators() {
        return mapper.toOperatorResponses(operators.findAllByOrderByPriorityAscDisplayNameAsc());
    }

    @Override
    @Transactional
    public OperatorResponse updateOperator(UUID operatorId, UpdateOperatorRequest request) {
        Operator operator = find(operatorId);
        requireFreeMember(operator, request.userId());
        operator.update(
                request.displayName(),
                request.priority(),
                request.bookableOnline(),
                request.active(),
                request.locationIds(),
                request.color(),
                request.userId());
        return mapper.toResponse(operator);
    }

    @Override
    @Transactional
    public void removeShift(UUID operatorId, UUID shiftId) {
        WorkShift shift = shifts.findById(shiftId)
                .filter(found -> found.getOperatorId().equals(operatorId))
                .orElseThrow(() -> new ResourceNotFoundException("Turno", shiftId));
        shifts.delete(shift);
    }

    @Override
    public OperatorResponse get(UUID operatorId) {
        return mapper.toResponse(find(operatorId));
    }

    @Override
    @Transactional
    public OperatorResponse createOperator(CreateOperatorRequest request) {
        Operator operator = new Operator(request.displayName(), request.priority(), request.locationIds());
        operator.addSkills(requireExistingSkills(request.skillIdsOrEmpty()));
        return mapper.toResponse(operators.save(operator));
    }

    @Override
    @Transactional
    public OperatorResponse assignAllSkills(UUID operatorId, UUID categoryId) {
        Operator operator = find(operatorId);
        List<Skill> toAssign;
        if (categoryId == null) {
            toAssign = skills.findByActiveTrue();
        } else {
            operator.addCategory(categoryId);
            toAssign = skills.findByCategoryIdAndActiveTrue(categoryId);
        }
        operator.addSkills(toAssign.stream().map(Skill::getId).toList());
        return mapper.toResponse(operator);
    }

    @Override
    @Transactional
    public OperatorResponse replaceSkills(UUID operatorId, Set<UUID> skillIds) {
        Operator operator = find(operatorId);
        operator.replaceSkills(requireExistingSkills(skillIds));
        return mapper.toResponse(operator);
    }

    @Override
    @Transactional
    public WorkShiftResponse addWeeklyShift(UUID operatorId, WorkShiftRequest request) {
        Operator operator = find(operatorId);
        if (!operator.worksAt(request.locationId())) {
            throw new BusinessRuleException("L'operatore non lavora nella sede indicata");
        }
        boolean overlaps = shifts
                .findByOperatorIdAndLocationIdAndDayOfWeek(operatorId, request.locationId(), request.dayOfWeek())
                .stream()
                .anyMatch(shift -> shift.getStartsAt().isBefore(request.endsAt())
                        && request.startsAt().isBefore(shift.getEndsAt()));
        if (overlaps) {
            throw new BusinessRuleException(
                    AgendaErrorCode.SHIFT_OVERLAP, "Questo turno si sovrappone a un altro dello stesso giorno");
        }
        WorkShift shift = new WorkShift(
                operatorId, request.locationId(), request.dayOfWeek(), request.startsAt(), request.endsAt());
        return mapper.toResponse(shifts.save(shift));
    }

    @Override
    public List<WorkShiftResponse> listShifts(UUID operatorId) {
        find(operatorId);
        return mapper.toShiftResponses(shifts.findByOperatorIdOrderByDayOfWeekAscStartsAtAsc(operatorId));
    }

    /** L'account deve essere di un membro dell'azienda e di un solo operatore. */
    private void requireFreeMember(Operator operator, @Nullable UUID userId) {
        if (userId == null || userId.equals(operator.getUserId())) {
            return;
        }
        if (users.listMembers().stream().noneMatch(member -> member.userId().equals(userId))) {
            throw new BusinessRuleException(
                    AgendaErrorCode.OPERATOR_ACCOUNT_NOT_VALID, "L'account scelto non fa parte di questa azienda");
        }
        operators.findByUserId(userId).stream().findFirst().ifPresent(other -> {
            throw new BusinessRuleException(
                    AgendaErrorCode.OPERATOR_ACCOUNT_NOT_VALID,
                    "L'account e' gia' collegato a " + other.getDisplayName());
        });
    }

    private Set<UUID> requireExistingSkills(Set<UUID> skillIds) {
        if (skills.findAllById(skillIds).size() != skillIds.size()) {
            throw new ResourceNotFoundException("Competenza", skillIds);
        }
        return skillIds;
    }

    private Operator find(UUID operatorId) {
        return operators.findById(operatorId).orElseThrow(() -> new ResourceNotFoundException("Operatore", operatorId));
    }
}
