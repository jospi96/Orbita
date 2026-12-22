package it.orbita.agenda.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import it.orbita.identity.dto.CreateUserRequest;

/** Nuovo utente che lavora in agenda: account, profili e dati da operatore in un solo passaggio. */
public record CreateStaffMemberRequest(
        @NotNull @Valid CreateUserRequest user,
        @NotNull @Valid StaffProfileRequest staff) {}
