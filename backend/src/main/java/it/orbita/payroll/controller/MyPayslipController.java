package it.orbita.payroll.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.payroll.dto.MySlip;
import it.orbita.payroll.model.SlipKind;
import it.orbita.payroll.service.MyPayslipService;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.FileResponses;

/** Area personale: i propri cedolini. */
@RestController
@RequestMapping(ApiPaths.PAYROLL + "/mine")
@Tag(name = "I miei cedolini")
@PreAuthorize("hasAuthority('PAYSLIPS_OWN')")
class MyPayslipController {

    private final MyPayslipService service;

    MyPayslipController(MyPayslipService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "I propri cedolini pubblicati, dal piu' recente")
    List<MySlip> mine() {
        return service.mine();
    }

    @GetMapping(value = "/{month}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Un proprio cedolino in PDF")
    ResponseEntity<byte[]> pdf(@PathVariable LocalDate month, @RequestParam(defaultValue = "ORDINARY") SlipKind kind) {
        return FileResponses.attachment(service.pdf(month, kind));
    }
}
