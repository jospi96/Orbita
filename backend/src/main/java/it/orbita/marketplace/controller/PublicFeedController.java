package it.orbita.marketplace.controller;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.marketplace.service.MarketplaceFeedService;
import it.orbita.shared.security.AttemptLimiter;
import it.orbita.shared.web.ApiPaths;

/** Cataloghi letti da Google e Meta. */
@RestController
@RequestMapping(ApiPaths.FEEDS)
@Tag(name = "Cataloghi esterni")
class PublicFeedController {

    private static final int MAX_PER_MINUTE = 10;

    private final MarketplaceFeedService feeds;
    private final AttemptLimiter reads;

    PublicFeedController(MarketplaceFeedService feeds, Clock clock) {
        this.feeds = feeds;
        this.reads = new AttemptLimiter(Duration.ofMinutes(1), clock);
    }

    @GetMapping(value = "/{token}.xml", produces = MediaType.APPLICATION_XML_VALUE)
    @Operation(summary = "Catalogo dei prodotti in formato RSS")
    ResponseEntity<byte[]> feed(@PathVariable String token) {
        // Preparare un catalogo grande costa: nessun canale lo legge piu' di qualche volta al giorno.
        if (reads.waitFor(token, MAX_PER_MINUTE).isPositive()) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        reads.record(token);
        return feeds.feed(token)
                .map(xml -> ResponseEntity.ok()
                        .header("X-Robots-Tag", "noindex")
                        .body(xml.getBytes(StandardCharsets.UTF_8)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
