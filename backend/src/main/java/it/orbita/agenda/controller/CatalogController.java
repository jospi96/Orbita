package it.orbita.agenda.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.agenda.dto.CategoryRequest;
import it.orbita.agenda.dto.CategoryResponse;
import it.orbita.agenda.dto.CreateServiceRequest;
import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.dto.SkillRequest;
import it.orbita.agenda.dto.SkillResponse;
import it.orbita.agenda.service.CatalogService;
import it.orbita.shared.web.ApiPaths;

/** Configurazione del catalogo (Admin/Manager). Fase 2: protetta da CATALOG_CONFIGURE. */
@RestController
@RequestMapping(ApiPaths.AGENDA)
@Tag(name = "Agenda - Catalogo")
class CatalogController {

    private final CatalogService catalog;

    CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/categories")
    @Operation(summary = "Elenca le categorie operatore")
    List<CategoryResponse> categories() {
        return catalog.listCategories();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una categoria operatore")
    @PreAuthorize("hasAuthority('CATALOG_CONFIGURE')")
    CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) {
        return catalog.createCategory(request);
    }

    @GetMapping("/skills")
    @Operation(summary = "Elenca le competenze")
    List<SkillResponse> skills() {
        return catalog.listSkills();
    }

    @PostMapping("/skills")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una competenza")
    @PreAuthorize("hasAuthority('CATALOG_CONFIGURE')")
    SkillResponse createSkill(@Valid @RequestBody SkillRequest request) {
        return catalog.createSkill(request);
    }

    @GetMapping("/services")
    @Operation(summary = "Elenca i servizi attivi")
    List<ServiceResponse> services() {
        return catalog.listServices();
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un servizio a fasi")
    @PreAuthorize("hasAuthority('CATALOG_CONFIGURE')")
    ServiceResponse createService(@Valid @RequestBody CreateServiceRequest request) {
        return catalog.createService(request);
    }
}
