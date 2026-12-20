package it.orbita.product.controller;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.product.dto.ImportReportResponse;
import it.orbita.product.service.ProductImportService;
import it.orbita.shared.web.ApiPaths;

/** Import del catalogo da CSV: prima l'anteprima, poi l'applicazione (PRODUCTS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.CATALOG + "/import")
@Tag(name = "Catalogo - Import CSV")
@PreAuthorize("hasAuthority('PRODUCTS_MANAGE')")
class ProductImportController {

    private final ProductImportService imports;

    ProductImportController(ProductImportService imports) {
        this.imports = imports;
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Anteprima dell'import: cosa cambierebbe e gli errori, senza salvare")
    ImportReportResponse preview(@RequestPart("file") MultipartFile file) throws IOException {
        return imports.preview(file.getBytes());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Applica l'import se nessuna riga ha errori")
    ImportReportResponse apply(@RequestPart("file") MultipartFile file) throws IOException {
        return imports.apply(file.getBytes());
    }
}
