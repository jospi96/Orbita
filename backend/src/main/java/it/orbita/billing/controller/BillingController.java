package it.orbita.billing.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.billing.dto.BillingIssueResponse;
import it.orbita.billing.dto.DocumentPageResponse;
import it.orbita.billing.dto.DocumentQuery;
import it.orbita.billing.dto.DocumentResponse;
import it.orbita.billing.dto.IssueInvoiceRequest;
import it.orbita.billing.dto.OrderBillingStatus;
import it.orbita.billing.dto.ReceiptRegisterResponse;
import it.orbita.billing.dto.RecipientDto;
import it.orbita.billing.dto.SdiOutcomeRequest;
import it.orbita.billing.model.DocumentType;
import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.service.BillingDocumentService;
import it.orbita.billing.service.BillingExportService;
import it.orbita.billing.service.SaleRegistrationService;
import it.orbita.shared.web.ApiPaths;

/** Fatture, note di credito e corrispettivi. Chi ha solo INVOICES_READ consulta ed esporta. */
@RestController
@RequestMapping(ApiPaths.BILLING)
@Tag(name = "Fatturazione")
@PreAuthorize("hasAuthority('INVOICES_READ')")
class BillingController {

    private static final String MANAGE = "hasAuthority('INVOICES_MANAGE')";

    private final BillingDocumentService documents;
    private final BillingExportService exports;
    private final SaleRegistrationService sales;

    BillingController(BillingDocumentService documents, BillingExportService exports, SaleRegistrationService sales) {
        this.documents = documents;
        this.exports = exports;
        this.sales = sales;
    }

    @GetMapping("/documents")
    @Operation(summary = "Fatture e note di credito, dalla piu' recente")
    DocumentPageResponse documents(
            @RequestParam(required = false) @Nullable DocumentType type,
            @RequestParam(required = false) @Nullable SdiStatus status,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return documents.search(new DocumentQuery(type, status, from, to, q), page, size);
    }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    @Operation(summary = "Emette la fattura di un ordine gia' incassato, anche se era tra i corrispettivi")
    DocumentResponse issue(@Valid @RequestBody IssueInvoiceRequest request) {
        return documents.issue(request);
    }

    @GetMapping("/documents/{id}")
    @Operation(summary = "Documento con righe, IVA e stato presso lo SDI")
    DocumentResponse document(@PathVariable UUID id) {
        return documents.get(id);
    }

    @PutMapping("/documents/{id}/recipient")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Corregge il cliente di un documento non accettato e prepara un nuovo file")
    DocumentResponse correct(@PathVariable UUID id, @Valid @RequestBody RecipientDto request) {
        return documents.correct(id, request);
    }

    @PostMapping("/documents/{id}/transmission")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Invia subito il documento allo SDI")
    DocumentResponse send(@PathVariable UUID id) {
        return documents.send(id);
    }

    @PutMapping("/documents/{id}/outcome")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Scrive a mano l'esito dello SDI")
    DocumentResponse outcome(@PathVariable UUID id, @Valid @RequestBody SdiOutcomeRequest request) {
        return documents.recordOutcome(id, request);
    }

    @GetMapping(value = "/documents/{id}/xml", produces = MediaType.APPLICATION_XML_VALUE)
    @Operation(summary = "File XML della fattura elettronica")
    ResponseEntity<byte[]> xml(@PathVariable UUID id) {
        return BillingFiles.download(documents.xml(id));
    }

    @GetMapping(value = "/documents/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Copia di cortesia in PDF")
    ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return BillingFiles.download(documents.pdf(id));
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Fattura o corrispettivo di un ordine")
    OrderBillingStatus ofOrder(@PathVariable UUID orderId) {
        return documents.ofOrder(orderId);
    }

    @GetMapping("/issues")
    @Operation(summary = "Vendite e rimborsi rimasti senza documento")
    List<BillingIssueResponse> issues() {
        return sales.issues();
    }

    @PostMapping("/issues/{id}/retry")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Riprova a registrare la vendita; restituisce le segnalazioni rimaste")
    List<BillingIssueResponse> retry(@PathVariable UUID id) {
        return sales.retry(id);
    }

    @GetMapping("/receipts")
    @Operation(summary = "Registro dei corrispettivi, un giorno per riga")
    ReceiptRegisterResponse receipts(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return exports.receipts(from, to);
    }

    @GetMapping(value = "/exports/receipts", produces = "text/csv")
    @Operation(summary = "Corrispettivi del periodo in CSV")
    ResponseEntity<byte[]> receiptsCsv(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return BillingFiles.download(exports.receiptsCsv(from, to));
    }

    @GetMapping(value = "/exports/documents", produces = "text/csv")
    @Operation(summary = "Fatture e note di credito del periodo in CSV")
    ResponseEntity<byte[]> documentsCsv(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return BillingFiles.download(exports.documentsCsv(from, to));
    }

    @GetMapping(value = "/exports/xml", produces = "application/zip")
    @Operation(summary = "File XML del periodo in un archivio zip")
    ResponseEntity<byte[]> xmlArchive(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return BillingFiles.download(exports.xmlArchive(from, to));
    }
}
