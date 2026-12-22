package it.orbita.workforce.controller;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.ExpenseFile;
import it.orbita.workforce.dto.ExpenseReportRequest;
import it.orbita.workforce.dto.ExpenseReportResponse;
import it.orbita.workforce.dto.MyExpenses;
import it.orbita.workforce.service.ExpenseService;

/** Area personale: trasferte e note spese di chi ha fatto l'accesso. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/my-expenses")
@Tag(name = "Personale - Le mie note spese")
@PreAuthorize("hasAuthority('EXPENSES_OWN')")
class MyExpenseController {

    private final ExpenseService service;

    MyExpenseController(ExpenseService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Le proprie note spese, con i lavori e le regole per scriverne una")
    MyExpenses mine() {
        return service.mine();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Scrive una nota spese")
    ExpenseReportResponse create(@Valid @RequestBody ExpenseReportRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica una nota spese non ancora mandata")
    ExpenseReportResponse update(@PathVariable UUID id, @Valid @RequestBody ExpenseReportRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina una nota spese non ancora mandata")
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    @PostMapping(path = "/{id}/items/{itemId}/receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Carica la ricevuta di una spesa (PDF, JPEG o PNG)")
    ExpenseReportResponse attach(
            @PathVariable UUID id, @PathVariable UUID itemId, @RequestPart("file") MultipartFile file)
            throws IOException {
        String name = Objects.requireNonNullElse(file.getOriginalFilename(), "ricevuta");
        return service.attach(id, itemId, new ExpenseFile(name, "", file.getBytes()));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Manda la nota spese al responsabile")
    ExpenseReportResponse submit(@PathVariable UUID id) {
        return service.submit(id);
    }

    @PostMapping("/{id}/withdraw")
    @Operation(summary = "Riprende una nota spese non ancora approvata")
    ExpenseReportResponse withdraw(@PathVariable UUID id) {
        return service.withdraw(id);
    }
}
