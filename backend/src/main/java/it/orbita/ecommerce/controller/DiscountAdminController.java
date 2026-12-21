package it.orbita.ecommerce.controller;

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

import it.orbita.ecommerce.dto.DiscountCodeDto;
import it.orbita.ecommerce.dto.DiscountRuleDto;
import it.orbita.ecommerce.service.DiscountAdminService;
import it.orbita.shared.web.ApiPaths;

/** Codici sconto e regole automatiche del negozio (Admin/Manager con STOREFRONT_MANAGE). */
@RestController
@RequestMapping(ApiPaths.SHOP_ADMIN)
@Tag(name = "Negozio online - Sconti")
@PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
class DiscountAdminController {

    private final DiscountAdminService discounts;

    DiscountAdminController(DiscountAdminService discounts) {
        this.discounts = discounts;
    }

    @GetMapping("/discount-codes")
    @Operation(summary = "Codici sconto, con quante volte sono stati usati")
    List<DiscountCodeDto> codes() {
        return discounts.codes();
    }

    @PostMapping("/discount-codes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un codice sconto")
    DiscountCodeDto createCode(@Valid @RequestBody DiscountCodeDto request) {
        return discounts.createCode(request);
    }

    @PutMapping("/discount-codes/{id}")
    @Operation(summary = "Modifica un codice sconto")
    DiscountCodeDto updateCode(@PathVariable UUID id, @Valid @RequestBody DiscountCodeDto request) {
        return discounts.updateCode(id, request);
    }

    @DeleteMapping("/discount-codes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un codice sconto (gli ordini che l'hanno usato lo conservano)")
    void deleteCode(@PathVariable UUID id) {
        discounts.deleteCode(id);
    }

    @GetMapping("/discount-rules")
    @Operation(summary = "Regole di sconto automatiche")
    List<DiscountRuleDto> rules() {
        return discounts.rules();
    }

    @PostMapping("/discount-rules")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una regola di sconto automatica")
    DiscountRuleDto createRule(@Valid @RequestBody DiscountRuleDto request) {
        return discounts.createRule(request);
    }

    @PutMapping("/discount-rules/{id}")
    @Operation(summary = "Modifica una regola di sconto automatica")
    DiscountRuleDto updateRule(@PathVariable UUID id, @Valid @RequestBody DiscountRuleDto request) {
        return discounts.updateRule(id, request);
    }

    @DeleteMapping("/discount-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina una regola di sconto automatica")
    void deleteRule(@PathVariable UUID id) {
        discounts.deleteRule(id);
    }
}
