package it.orbita.extension.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.extension.dto.ExtensionResponse;
import it.orbita.extension.dto.UpdateExtensionRequest;
import it.orbita.extension.model.ExtensionType;
import it.orbita.extension.service.ExtensionService;
import it.orbita.shared.web.ApiPaths;

/** Estensioni dell'azienda: elenco e attivazione (Admin/Manager con EXTENSIONS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.EXTENSIONS)
@Tag(name = "Estensioni")
@PreAuthorize("hasAuthority('EXTENSIONS_MANAGE')")
class ExtensionController {

    private final ExtensionService extensions;

    ExtensionController(ExtensionService extensions) {
        this.extensions = extensions;
    }

    @GetMapping
    @Operation(summary = "Elenca le estensioni disponibili con il loro stato")
    List<ExtensionResponse> list(@RequestParam(required = false) @Nullable ExtensionType type) {
        return extensions.list(type);
    }

    @PutMapping("/{code}")
    @Operation(summary = "Attiva, disattiva o configura un'estensione")
    ExtensionResponse update(@PathVariable String code, @Valid @RequestBody UpdateExtensionRequest request) {
        return extensions.update(code, request);
    }
}
