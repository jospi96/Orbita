package it.orbita.appearance.controller;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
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

import it.orbita.appearance.dto.MediaResponse;
import it.orbita.appearance.dto.MediaUpload;
import it.orbita.appearance.dto.TemplateResponse;
import it.orbita.appearance.dto.ThemeRequest;
import it.orbita.appearance.dto.ThemeResponse;
import it.orbita.appearance.model.MediaKind;
import it.orbita.appearance.service.AppearanceService;
import it.orbita.appearance.service.MediaService;
import it.orbita.shared.web.ApiPaths;

/** Sezione Aspetto delle impostazioni (super admin): tema, template e immagini. */
@RestController
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequestMapping(ApiPaths.ADMIN + "/appearance")
@Tag(name = "Impostazioni - Aspetto")
class AdminAppearanceController {

    private final AppearanceService appearance;
    private final MediaService media;

    AdminAppearanceController(AppearanceService appearance, MediaService media) {
        this.appearance = appearance;
        this.media = media;
    }

    @GetMapping("/templates")
    @Operation(summary = "Template grafici disponibili")
    List<TemplateResponse> templates() {
        return appearance.templates();
    }

    @GetMapping("/platform")
    @Operation(summary = "Tema della piattaforma")
    ThemeResponse platform() {
        return appearance.platform();
    }

    @PutMapping("/platform")
    @Operation(summary = "Salva il tema della piattaforma")
    ThemeResponse updatePlatform(@Valid @RequestBody ThemeRequest request) {
        return appearance.updatePlatform(request);
    }

    @GetMapping("/tenants/{tenantId}")
    @Operation(summary = "Tema di un salone (o quello della piattaforma, se non ne ha uno)")
    ThemeResponse tenant(@PathVariable UUID tenantId) {
        return appearance.effective(tenantId);
    }

    @PutMapping("/tenants/{tenantId}")
    @Operation(summary = "Salva il tema di un salone")
    ThemeResponse updateTenant(@PathVariable UUID tenantId, @Valid @RequestBody ThemeRequest request) {
        return appearance.updateTenant(tenantId, request);
    }

    @DeleteMapping("/tenants/{tenantId}")
    @Operation(summary = "Il salone torna al tema della piattaforma")
    ThemeResponse resetTenant(@PathVariable UUID tenantId) {
        return appearance.resetTenant(tenantId);
    }

    @PostMapping(path = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Carica un'immagine (PNG, JPEG, WebP; ICO solo per la favicon)")
    MediaResponse upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam MediaKind kind,
            @RequestParam(required = false) @Nullable UUID tenantId)
            throws IOException {
        return media.upload(new MediaUpload(kind, tenantId, file.getOriginalFilename(), file.getBytes()));
    }
}
