package it.orbita.consulting.controller;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.consulting.dto.OfferAnswerRequest;
import it.orbita.consulting.dto.PublicOfferResponse;
import it.orbita.consulting.service.PublicOfferService;
import it.orbita.shared.web.ApiPaths;

/** Offerta aperta dal cliente: la protegge il link segreto. */
@RestController
@RequestMapping(ApiPaths.PUBLIC_OFFERS + "/{token}")
@Tag(name = "Offerta dal link")
class PublicOfferController {

    private final PublicOfferService service;

    PublicOfferController(PublicOfferService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Legge l'offerta")
    PublicOfferResponse get(@PathVariable String token) {
        return service.get(token);
    }

    @PostMapping("/answer")
    @Operation(summary = "Accetta o rifiuta l'offerta")
    PublicOfferResponse answer(@PathVariable String token, @Valid @RequestBody OfferAnswerRequest request) {
        return service.answer(token, request);
    }

    @GetMapping(value = "/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Scarica il PDF dell'offerta")
    ResponseEntity<byte[]> pdf(@PathVariable String token) {
        return OfferFiles.download(service.pdf(token));
    }
}
