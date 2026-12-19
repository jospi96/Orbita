package it.orbita.agenda.controller;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import it.orbita.agenda.dto.UpdateOperatorRequest;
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
    @Operation(summary = "Elenca gli operatori per priorita': solo gli attivi, salvo includeInactive")
    @PreAuthorize("hasAnyAuthority('STAFF_MANAGE', 'AGENDA_VIEW_ALL', 'AGENDA_EDIT_OWN')")
    List<OperatorResponse> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return includeInactive ? staff.listAllOperators() : staff.listOperators();
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un operatore: nome, priorita', sedi, prenotabilita' online, colore")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    OperatorResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateOperatorRequest request) {
        return staff.updateOperator(id, request);
    }

    @DeleteMapping("/{id}/shifts/{shiftId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un turno settimanale")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    void removeShift(@PathVariable UUID id, @PathVariable UUID shiftId) {
        staff.removeShift(id, shiftId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio di un operatore")
    @PreAuthorize("hasAnyAuthority('STAFF_MANAGE', 'AGENDA_VIEW_ALL')")
    OperatorResponse get(@PathVariable UUID id) {
        return staff.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un operatore")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    OperatorResponse create(@Valid @RequestBody CreateOperatorRequest request) {
        return staff.createOperator(request);
    }

    @PostMapping("/{id}/skills/select-all")
    @Operation(summary = "Assegna tutte le competenze, o tutte quelle di una categoria")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    OperatorResponse selectAllSkills(@PathVariable UUID id, @RequestParam(required = false) UUID categoryId) {
        return staff.assignAllSkills(id, categoryId);
    }

    @PutMapping("/{id}/skills")
    @Operation(summary = "Sostituisce le competenze dell'operatore")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    OperatorResponse replaceSkills(@PathVariable UUID id, @RequestBody @NotNull Set<@NotNull UUID> skillIds) {
        return staff.replaceSkills(id, skillIds);
    }

    @GetMapping("/{id}/shifts")
    @Operation(summary = "Turni settimanali dell'operatore")
    @PreAuthorize("hasAnyAuthority('STAFF_MANAGE', 'AGENDA_VIEW_ALL')")
    List<WorkShiftResponse> shifts(@PathVariable UUID id) {
        return staff.listShifts(id);
    }

    @PostMapping("/{id}/shifts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un turno settimanale")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    WorkShiftResponse addShift(@PathVariable UUID id, @Valid @RequestBody WorkShiftRequest request) {
        return staff.addWeeklyShift(id, request);
    }
}
