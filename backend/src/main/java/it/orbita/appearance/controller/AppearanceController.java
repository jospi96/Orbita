package it.orbita.appearance.controller;

import java.time.Duration;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.appearance.dto.MediaContent;
import it.orbita.appearance.dto.ThemeResponse;
import it.orbita.appearance.service.AppearanceService;
import it.orbita.appearance.service.MediaService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.web.ApiPaths;

/** Tema e immagini pubblici: servono alla pagina di login e alla prenotazione online. */
@RestController
@Tag(name = "Aspetto")
class AppearanceController {

    private final AppearanceService appearance;
    private final MediaService media;

    AppearanceController(AppearanceService appearance, MediaService media) {
        this.appearance = appearance;
        this.media = media;
    }

    @GetMapping(ApiPaths.APPEARANCE)
    @Operation(summary = "Tema da applicare: del salone indicato (header o token) o della piattaforma")
    ThemeResponse current() {
        return appearance.effective(TenantContext.current().orElse(null));
    }

    @GetMapping(ApiPaths.MEDIA + "/{id}")
    @Operation(summary = "Immagine caricata (logo, favicon, copertina)")
    ResponseEntity<byte[]> image(@PathVariable UUID id) {
        MediaContent content = media.load(id);
        // Un id non cambia mai contenuto: il browser puo' tenerlo in cache a lungo.
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.contentType()))
                .cacheControl(
                        CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(content.bytes());
    }
}
