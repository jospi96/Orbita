package it.orbita.agenda.controller;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.dto.WorkShiftResponse;
import it.orbita.agenda.service.StaffService;
import it.orbita.shared.web.ApiPaths;

/** Gestione dello staff (Admin/Manager). Fase 2: protetta da STAFF_MANAGE. */
@RestController
@RequestMapping(ApiPaths.AGENDA + "/operators")
@Tag(name = "Agenda - Staff")
class StaffController {

    private final StaffService staff;

    StaffController(StaffService staff) {
        this.staff = staff;
    }

    @GetMapping
    @Operation(summary = "Elenca gli operatori attivi per priorita'")
    List<OperatorResponse> list() {
        return staff.listOperators();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio di un operatore")
    OperatorResponse get(@PathVariable UUID id) {
        return staff.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un operatore")
    OperatorResponse create(@Valid @RequestBody CreateOperatorRequest request) {
        return staff.createOperator(request);
    }

    @PostMapping("/{id}/skills/select-all")
    @Operation(summary = "Assegna tutte le competenze, o tutte quelle di una categoria")
    OperatorResponse selectAllSkills(@PathVariable UUID id, @RequestParam(required = false) UUID categoryId) {
        return staff.assignAllSkills(id, categoryId);
    }

    @PutMapping("/{id}/skills")
    @Operation(summary = "Sostituisce le competenze dell'operatore")
    OperatorResponse replaceSkills(@PathVariable UUID id, @RequestBody @NotNull Set<@NotNull UUID> skillIds) {
        return staff.replaceSkills(id, skillIds);
    }

    @GetMapping("/{id}/shifts")
    @Operation(summary = "Turni settimanali dell'operatore")
    List<WorkShiftResponse> shifts(@PathVariable UUID id) {
        return staff.listShifts(id);
    }

    @PostMapping("/{id}/shifts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un turno settimanale")
    WorkShiftResponse addShift(@PathVariable UUID id, @Valid @RequestBody WorkShiftRequest request) {
        return staff.addWeeklyShift(id, request);
    }
}
