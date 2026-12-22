package it.orbita.billing.controller;

import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.billing.dto.CustomerDocumentResponse;
import it.orbita.billing.service.CustomerDocumentService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.shared.web.ApiPaths;

/** Documenti che il cliente scarica dalla pagina del suo ordine. */
@RestController
@RequestMapping(ApiPaths.SHOP + "/orders/{token}/documents")
@Tag(name = "Negozio - Documenti dell'ordine")
class CustomerDocumentController {

    private final CustomerDocumentService documents;

    CustomerDocumentController(CustomerDocumentService documents) {
        this.documents = documents;
    }

    @GetMapping
    @Operation(summary = "Fatture e note di credito dell'ordine")
    List<CustomerDocumentResponse> list(HttpServletRequest request, @PathVariable String token) {
        return documents.list(TenantFilter.shopDomain(request), token);
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Copia di cortesia in PDF")
    ResponseEntity<byte[]> pdf(HttpServletRequest request, @PathVariable String token, @PathVariable UUID id) {
        return BillingFiles.download(documents.pdf(TenantFilter.shopDomain(request), token, id));
    }
}
