package it.orbita.marketplace.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.marketplace.dto.ChannelResponse;
import it.orbita.marketplace.dto.ChannelSetupDto;
import it.orbita.marketplace.dto.ListingPageResponse;
import it.orbita.marketplace.dto.SalePageResponse;
import it.orbita.marketplace.model.ListingStatus;
import it.orbita.marketplace.service.MarketplaceService;
import it.orbita.product.dto.PublicCategory;
import it.orbita.shared.web.ApiPaths;

/** Marketplace e cataloghi esterni dell'azienda. Le credenziali si salvano nelle estensioni. */
@RestController
@RequestMapping(ApiPaths.MARKETPLACE)
@Tag(name = "Marketplace")
@PreAuthorize("hasAuthority('INTEGRATIONS_MANAGE')")
class MarketplaceController {

    private final MarketplaceService marketplace;

    MarketplaceController(MarketplaceService marketplace) {
        this.marketplace = marketplace;
    }

    @GetMapping("/channels")
    @Operation(summary = "Canali disponibili con il loro stato")
    List<ChannelResponse> channels() {
        return marketplace.channels();
    }

    @PutMapping("/channels/{code}")
    @Operation(summary = "Sceglie cosa pubblicare su un canale")
    ChannelResponse updateChannel(@PathVariable String code, @Valid @RequestBody ChannelSetupDto request) {
        return marketplace.update(code, request);
    }

    @PostMapping("/channels/{code}/sync")
    @Operation(summary = "Allinea il canale appena possibile")
    ChannelResponse syncChannel(@PathVariable String code) {
        return marketplace.requestSync(code);
    }

    @PostMapping("/channels/{code}/feed-url")
    @Operation(summary = "Cambia l'indirizzo segreto del catalogo")
    ChannelResponse changeFeedUrl(@PathVariable String code) {
        return marketplace.changeFeedUrl(code);
    }

    @GetMapping("/channels/{code}/listings")
    @Operation(summary = "Articoli pubblicati, in attesa o rifiutati")
    ListingPageResponse listings(
            @PathVariable String code,
            @RequestParam(required = false) @Nullable ListingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return marketplace.listings(code, status, page, size);
    }

    @GetMapping("/channels/{code}/sales")
    @Operation(summary = "Vendite del canale e loro effetto sul magazzino")
    SalePageResponse sales(
            @PathVariable String code,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return marketplace.sales(code, page, size);
    }

    @GetMapping("/storefronts")
    @Operation(summary = "Insegne da cui pubblicare")
    List<StorefrontResponse> storefronts() {
        return marketplace.storefronts();
    }

    @GetMapping("/products")
    @Operation(summary = "Prodotti in vendita da pubblicare, per testo o per id")
    List<ShopProduct> products(
            @RequestParam UUID storefrontId,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") List<UUID> ids) {
        return marketplace.products(storefrontId, ids, q);
    }

    @GetMapping("/categories")
    @Operation(summary = "Categorie del catalogo da abbinare a quelle del canale")
    List<PublicCategory> categories(@RequestParam UUID storefrontId) {
        return marketplace.categories(storefrontId);
    }
}
