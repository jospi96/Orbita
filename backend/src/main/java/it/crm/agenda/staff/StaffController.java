package it.crm.agenda.staff;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Gestione staff (Admin/Manager). TODO: proteggere con STAFF_MANAGE. */
@RestController
@RequestMapping("/api/agenda/operators")
class StaffController {

    private final OperatorRepository operators;
    private final StaffService staff;

    StaffController(OperatorRepository operators, StaffService staff) {
        this.operators = operators;
        this.staff = staff;
    }

    record OperatorDto(UUID id, String displayName, int priority, boolean bookableOnline, Set<UUID> locationIds,
            Set<UUID> categoryIds, Set<UUID> skillIds) {
        static OperatorDto of(Operator o) {
            return new OperatorDto(o.getId(), o.getDisplayName(), o.getPriority(), o.isBookableOnline(),
                    o.getLocationIds(), o.getCategoryIds(), o.getSkillIds());
        }
    }

    record CreateOperatorRequest(@NotBlank String displayName, int priority, @NotEmpty Set<UUID> locationIds) {
    }

    @GetMapping
    List<OperatorDto> list() {
        return operators.findByActiveTrueOrderByPriorityAsc().stream().map(OperatorDto::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OperatorDto create(@Valid @RequestBody CreateOperatorRequest request) {
        return OperatorDto.of(operators.save(
                new Operator(request.displayName(), request.priority(), request.locationIds())));
    }

    /** "Seleziona tutte": tutte le competenze, o solo quelle di una categoria. */
    @PostMapping("/{id}/skills/select-all")
    OperatorDto selectAllSkills(@PathVariable UUID id, @RequestParam(required = false) UUID categoryId) {
        Operator operator = categoryId == null
                ? staff.assignAllSkills(id)
                : staff.assignAllSkillsOfCategory(id, categoryId);
        return OperatorDto.of(operator);
    }

    @PutMapping("/{id}/skills")
    OperatorDto replaceSkills(@PathVariable UUID id, @RequestBody Set<UUID> skillIds) {
        Operator operator = staff.get(id);
        operator.replaceSkills(skillIds);
        return OperatorDto.of(operators.save(operator));
    }
}
