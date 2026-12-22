package it.orbita.agenda.service.impl;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.orbita.agenda.dao.OperatorRepository;
import it.orbita.agenda.dao.SkillRepository;
import it.orbita.agenda.dao.WorkShiftRepository;
import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.UpdateOperatorRequest;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.entity.Operator;
import it.orbita.agenda.entity.Skill;
import it.orbita.agenda.entity.WorkShift;
import it.orbita.agenda.mapper.StaffMapper;
import it.orbita.identity.service.UserService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.support.TestEntities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceImplTest {

    @Mock
    OperatorRepository operators;

    @Mock
    SkillRepository skills;

    @Mock
    WorkShiftRepository shifts;

    @Mock
    UserService users;

    private StaffServiceImpl staff;
    private final UUID location = UUID.randomUUID();
    private final UUID category = UUID.randomUUID();
    private Operator anna;

    @BeforeEach
    void setUp() {
        staff = new StaffServiceImpl(operators, skills, shifts, users, Mappers.getMapper(StaffMapper.class));
        anna = TestEntities.withRandomId(new Operator("Anna", 1, Set.of(location)));
    }

    @Test
    void selectAllAssignsEveryActiveSkill() {
        var cut = TestEntities.withRandomId(new Skill("Taglio", category));
        var color = TestEntities.withRandomId(new Skill("Colore", category));
        when(operators.findById(anna.getId())).thenReturn(Optional.of(anna));
        when(skills.findByActiveTrue()).thenReturn(List.of(cut, color));

        var response = staff.assignAllSkills(anna.getId(), null);

        assertThat(response.skillIds()).containsExactlyInAnyOrder(cut.getId(), color.getId());
    }

    @Test
    void selectAllOfACategoryAlsoAssignsTheCategory() {
        var cut = TestEntities.withRandomId(new Skill("Taglio", category));
        when(operators.findById(anna.getId())).thenReturn(Optional.of(anna));
        when(skills.findByCategoryIdAndActiveTrue(category)).thenReturn(List.of(cut));

        var response = staff.assignAllSkills(anna.getId(), category);

        assertThat(response.categoryIds()).containsExactly(category);
        assertThat(response.skillIds()).containsExactly(cut.getId());
    }

    @Test
    void unknownSkillsAreRejectedOnCreate() {
        var unknown = UUID.randomUUID();
        when(skills.findAllById(Set.of(unknown))).thenReturn(List.of());

        assertThatThrownBy(() ->
                        staff.createOperator(new CreateOperatorRequest("Bruno", 2, Set.of(location), Set.of(unknown))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shiftMustBeInALocationWhereTheOperatorWorks() {
        when(operators.findById(anna.getId())).thenReturn(Optional.of(anna));
        var elsewhere =
                new WorkShiftRequest(UUID.randomUUID(), DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(13, 0));

        assertThatThrownBy(() -> staff.addWeeklyShift(anna.getId(), elsewhere))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void shiftIsSavedForTheOperator() {
        when(operators.findById(anna.getId())).thenReturn(Optional.of(anna));
        when(shifts.save(any())).thenAnswer(call -> call.getArgument(0));

        var response = staff.addWeeklyShift(
                anna.getId(),
                new WorkShiftRequest(location, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(13, 0)));

        assertThat(response.operatorId()).isEqualTo(anna.getId());
        assertThat(response.dayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
    }

    @Test
    void anAccountOutsideTheCompanyCannotBeLinked() {
        when(operators.findById(anna.getId())).thenReturn(Optional.of(anna));
        when(users.listMembers()).thenReturn(List.of());
        var request = new UpdateOperatorRequest("Anna", 1, true, true, Set.of(location), null, UUID.randomUUID());

        assertThatThrownBy(() -> staff.updateOperator(anna.getId(), request)).hasMessageContaining("non fa parte");
    }

    @Test
    void overlappingShiftsOfTheSameDayAreRefused() {
        when(operators.findById(anna.getId())).thenReturn(Optional.of(anna));
        when(shifts.findByOperatorIdAndLocationIdAndDayOfWeek(anna.getId(), location, DayOfWeek.MONDAY))
                .thenReturn(List.of(new WorkShift(
                        anna.getId(), location, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(13, 0))));
        var request = new WorkShiftRequest(location, DayOfWeek.MONDAY, LocalTime.of(12, 0), LocalTime.of(18, 0));

        assertThatThrownBy(() -> staff.addWeeklyShift(anna.getId(), request)).hasMessageContaining("si sovrappone");
    }
}
