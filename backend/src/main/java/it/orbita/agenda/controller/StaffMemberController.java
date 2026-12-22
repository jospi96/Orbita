package it.orbita.agenda.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.agenda.dto.CreateStaffMemberRequest;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.StaffProfileRequest;
import it.orbita.agenda.service.StaffMemberService;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.shared.web.ApiPaths;

/** Lo staff dell'agenda gestito dalla sezione Utenti. */
@RestController
@RequestMapping(ApiPaths.AGENDA + "/staff-members")
@PreAuthorize("hasAuthority('USERS_MANAGE') and hasAuthority('STAFF_MANAGE')")
@Tag(name = "Agenda - Utenti in agenda")
class StaffMemberController {

    private final StaffMemberService staff;

    StaffMemberController(StaffMemberService staff) {
        this.staff = staff;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un utente e il suo operatore in agenda")
    MemberResponse create(@Valid @RequestBody CreateStaffMemberRequest request) {
        return staff.create(request);
    }

    @PutMapping("/{userId}")
    @Operation(summary = "Mette un utente in agenda o ne cambia sedi, competenze e colore")
    OperatorResponse save(@PathVariable UUID userId, @Valid @RequestBody StaffProfileRequest request) {
        return staff.save(userId, request);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Toglie un utente dall'agenda, se non ha appuntamenti futuri")
    void remove(@PathVariable UUID userId) {
        staff.remove(userId);
    }
}
