package it.orbita.helpdesk.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.customer.service.CustomerAccountService;
import it.orbita.helpdesk.dto.CustomerSupportResponse;
import it.orbita.helpdesk.dto.QuestionRequest;
import it.orbita.helpdesk.dto.QuestionResponse;
import it.orbita.helpdesk.dto.QuestionsInfoResponse;
import it.orbita.helpdesk.dto.SupportMessageRequest;
import it.orbita.helpdesk.service.QuestionService;
import it.orbita.shared.web.ApiPaths;

/** Domande dalla home del negozio e del salone, anche senza account. */
@RestController
@RequestMapping(ApiPaths.CUSTOMER_AREA + "/questions")
@Tag(name = "Area cliente - Domande")
class QuestionController {

    private final QuestionService support;

    QuestionController(QuestionService support) {
        this.support = support;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Fa una domanda, anche senza account; la risposta ha il segreto per seguirla")
    QuestionResponse open(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session,
            @Valid @RequestBody QuestionRequest body,
            HttpServletRequest request) {
        return support.open(session, body, request.getRemoteAddr());
    }

    @GetMapping("/{token}")
    @Operation(summary = "Conversazione, per chi ha il link")
    CustomerSupportResponse get(@PathVariable String token) {
        return support.get(token);
    }

    @PostMapping("/{token}/messages")
    @Operation(summary = "Il cliente scrive ancora: la domanda torna da gestire")
    CustomerSupportResponse write(@PathVariable String token, @Valid @RequestBody SupportMessageRequest body) {
        return support.write(token, body.message());
    }

    @PostMapping("/{token}/operator")
    @Operation(summary = "Il cliente chiede una persona: l'assistente automatico non risponde piu'")
    CustomerSupportResponse askForOperator(@PathVariable String token) {
        return support.askForOperator(token);
    }

    @GetMapping
    @Operation(summary = "Se alle domande standard risponde un assistente automatico")
    QuestionsInfoResponse info() {
        return support.info();
    }
}
