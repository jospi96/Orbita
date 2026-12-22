package it.orbita.identity.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.identity.dto.SetPasswordRequest;
import it.orbita.identity.dto.UpdateMemberRequest;
import it.orbita.identity.service.UserService;
import it.orbita.shared.web.ApiPaths;

/** Staff del salone corrente. */
@RestController
@RequestMapping(ApiPaths.API_V1 + "/users")
@PreAuthorize("hasAuthority('USERS_MANAGE')")
@Tag(name = "Utenti del salone")
class UserController {

    private final UserService users;

    UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "Membri dello staff con i loro ruoli")
    List<MemberResponse> list() {
        return users.listMembers();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un membro; se l'email esiste gia' riusa l'account")
    MemberResponse add(@Valid @RequestBody CreateUserRequest request) {
        return users.addMember(request);
    }

    @PutMapping("/{userId}")
    @Operation(summary = "Modifica dati e profili del membro")
    MemberResponse update(@PathVariable UUID userId, @Valid @RequestBody UpdateMemberRequest request) {
        return users.updateMember(userId, request);
    }

    @PutMapping("/{userId}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Reimposta la password del membro e chiude le sue sessioni")
    void setPassword(@PathVariable UUID userId, @Valid @RequestBody SetPasswordRequest request) {
        users.setPassword(userId, request);
    }

    @PostMapping("/{userId}/suspend")
    @Operation(summary = "Sospende l'accesso del membro a questa azienda")
    MemberResponse suspend(@PathVariable UUID userId) {
        return users.suspendMember(userId);
    }

    @PostMapping("/{userId}/activate")
    @Operation(summary = "Riattiva l'accesso del membro")
    MemberResponse activate(@PathVariable UUID userId) {
        return users.activateMember(userId);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Toglie il membro dal salone")
    void remove(@PathVariable UUID userId) {
        users.removeMember(userId);
    }
}
