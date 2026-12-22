package it.orbita.ecommerce.controller;

import java.io.IOException;
import java.util.List;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.DomainRequest;
import it.orbita.ecommerce.dto.ExchangeRateResponse;
import it.orbita.ecommerce.dto.MenuNode;
import it.orbita.ecommerce.dto.StorefrontRequest;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.ecommerce.dto.TestimonialRequest;
import it.orbita.ecommerce.dto.TestimonialResponse;
import it.orbita.ecommerce.service.ExchangeRateService;
import it.orbita.ecommerce.service.MenuAdminService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.ecommerce.service.TestimonialAdminService;
import it.orbita.shared.web.ApiPaths;

/** Gestione del negozio online: insegne, domini, menu, "Dicono di noi" (Admin/Manager con STOREFRONT_MANAGE). */
@RestController
@RequestMapping(ApiPaths.SHOP_ADMIN)
@Tag(name = "Negozio online - Gestione")
@PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
class ShopAdminController {

    private final StorefrontAdminService storefronts;
    private final MenuAdminService menus;
    private final TestimonialAdminService testimonials;
    private final ExchangeRateService rates;

    ShopAdminController(
            StorefrontAdminService storefronts,
            MenuAdminService menus,
            TestimonialAdminService testimonials,
            ExchangeRateService rates) {
        this.storefronts = storefronts;
        this.menus = menus;
        this.testimonials = testimonials;
        this.rates = rates;
    }

    @GetMapping("/storefronts")
    @PreAuthorize("hasAnyAuthority('STOREFRONT_MANAGE', 'ORDERS_MANAGE', 'QUOTES_MANAGE', 'INVOICES_MANAGE')")
    @Operation(summary = "Elenca le insegne")
    List<StorefrontResponse> list() {
        return storefronts.list();
    }

    @GetMapping("/storefronts/{id}")
    @Operation(summary = "Dettaglio di un'insegna")
    StorefrontResponse get(@PathVariable UUID id) {
        return storefronts.get(id);
    }

    @PostMapping("/storefronts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un'insegna")
    StorefrontResponse create(@Valid @RequestBody StorefrontRequest request) {
        return storefronts.create(request);
    }

    @PutMapping("/storefronts/{id}")
    @Operation(summary = "Modifica impostazioni, lingue, valute e footer di un'insegna")
    StorefrontResponse update(@PathVariable UUID id, @Valid @RequestBody StorefrontRequest request) {
        return storefronts.update(id, request);
    }

    @PostMapping("/storefronts/{id}/domains")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Collega un dominio all'insegna")
    StorefrontResponse addDomain(@PathVariable UUID id, @Valid @RequestBody DomainRequest request) {
        return storefronts.addDomain(id, request.domain());
    }

    @DeleteMapping("/storefronts/{id}/domains")
    @Operation(summary = "Scollega un dominio dall'insegna")
    StorefrontResponse removeDomain(@PathVariable UUID id, @RequestParam String domain) {
        return storefronts.removeDomain(id, domain);
    }

    @PostMapping(path = "/storefronts/{id}/hero-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Carica l'immagine della home, mostrata al posto del nome dell'insegna")
    StorefrontResponse uploadHeroImage(@PathVariable UUID id, @RequestPart("file") MultipartFile file)
            throws IOException {
        return storefronts.changeHeroImage(id, file.getOriginalFilename(), file.getBytes());
    }

    @DeleteMapping("/storefronts/{id}/hero-image")
    @Operation(summary = "Toglie l'immagine della home: torna il nome dell'insegna")
    StorefrontResponse removeHeroImage(@PathVariable UUID id) {
        return storefronts.removeHeroImage(id);
    }

    @GetMapping("/storefronts/{id}/menu")
    @Operation(summary = "Menu dell'insegna")
    List<MenuNode> menu(@PathVariable UUID id) {
        return menus.get(id);
    }

    @PutMapping("/storefronts/{id}/menu")
    @Operation(summary = "Sostituisce il menu dell'insegna")
    List<MenuNode> replaceMenu(@PathVariable UUID id, @RequestBody List<@Valid MenuNode> menu) {
        return menus.replace(id, menu);
    }

    @GetMapping("/storefronts/{id}/testimonials")
    @Operation(summary = "Opinioni dei clienti (\"Dicono di noi\")")
    List<TestimonialResponse> testimonials(@PathVariable UUID id) {
        return testimonials.list(id);
    }

    @PostMapping("/storefronts/{id}/testimonials")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un'opinione")
    TestimonialResponse createTestimonial(@PathVariable UUID id, @Valid @RequestBody TestimonialRequest request) {
        return testimonials.create(id, request);
    }

    @PutMapping("/testimonials/{id}")
    @Operation(summary = "Modifica un'opinione")
    TestimonialResponse updateTestimonial(@PathVariable UUID id, @Valid @RequestBody TestimonialRequest request) {
        return testimonials.update(id, request);
    }

    @DeleteMapping("/testimonials/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Toglie un'opinione")
    void deleteTestimonial(@PathVariable UUID id) {
        testimonials.delete(id);
    }

    @GetMapping("/exchange-rates")
    @PreAuthorize("hasAnyAuthority('STOREFRONT_MANAGE', 'PRODUCTS_MANAGE')")
    @Operation(summary = "Cambi dall'euro in uso per le valute del negozio")
    List<ExchangeRateResponse> exchangeRates() {
        return rates.list();
    }
}
