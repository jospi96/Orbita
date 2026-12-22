package it.orbita.consulting.controller;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.consulting.dto.HoursAnswerRequest;
import it.orbita.consulting.dto.PublicHoursResponse;
import it.orbita.consulting.service.PublicHoursService;
import it.orbita.shared.web.ApiPaths;

/** Ore da confermare aperte dal cliente: le protegge il link segreto. */
@RestController
@RequestMapping(ApiPaths.PUBLIC_HOURS + "/{token}")
@Tag(name = "Ore dal link")
class PublicHoursController {

    private final PublicHoursService service;

    PublicHoursController(PublicHoursService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Legge le ore da confermare")
    PublicHoursResponse get(@PathVariable String token) {
        return service.get(token);
    }

    @PostMapping("/answer")
    @Operation(summary = "Conferma le ore o segnala cosa non torna")
    PublicHoursResponse answer(@PathVariable String token, @Valid @RequestBody HoursAnswerRequest request) {
        return service.answer(token, request);
    }
}
