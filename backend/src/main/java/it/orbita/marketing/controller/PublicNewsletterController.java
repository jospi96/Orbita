package it.orbita.marketing.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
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

import it.orbita.marketing.dto.ContactPreferences;
import it.orbita.marketing.dto.ContactPreferencesRequest;
import it.orbita.marketing.dto.NewsletterInfo;
import it.orbita.marketing.dto.NewsletterSubscribeRequest;
import it.orbita.marketing.service.NewsletterService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.shared.web.ApiPaths;

/** Newsletter nel negozio: iscrizione con conferma e preferenze, lette con il link delle email. */
@RestController
@RequestMapping(ApiPaths.SHOP + "/newsletter")
@Tag(name = "Negozio online - Newsletter")
class PublicNewsletterController {

    private final NewsletterService newsletter;

    PublicNewsletterController(NewsletterService newsletter) {
        this.newsletter = newsletter;
    }

    @GetMapping
    @Operation(summary = "Se il negozio offre la newsletter e il promemoria del carrello")
    NewsletterInfo info(HttpServletRequest request) {
        return newsletter.info(TenantFilter.shopDomain(request));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Chiede l'iscrizione: arriva un'email con il link per confermare")
    void subscribe(HttpServletRequest request, @Valid @RequestBody NewsletterSubscribeRequest body) {
        newsletter.subscribe(TenantFilter.shopDomain(request), body, request.getRemoteAddr());
    }

    @PostMapping("/contacts/{token}/confirm")
    @Operation(summary = "Conferma l'iscrizione dal link dell'email")
    ContactPreferences confirm(@PathVariable String token) {
        return newsletter.confirm(token);
    }

    @GetMapping("/contacts/{token}")
    @Operation(summary = "Preferenze di chi riceve le email")
    ContactPreferences preferences(@PathVariable String token) {
        return newsletter.preferences(token);
    }

    @PutMapping("/contacts/{token}")
    @Operation(summary = "Cambia le preferenze sulle email")
    ContactPreferences updatePreferences(
            @PathVariable String token, @Valid @RequestBody ContactPreferencesRequest request) {
        return newsletter.updatePreferences(token, request);
    }

    @PostMapping("/contacts/{token}/unsubscribe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Disiscrizione in un clic, chiamata dai programmi di posta (RFC 8058)")
    void unsubscribe(@PathVariable String token) {
        newsletter.unsubscribe(token);
    }
}
