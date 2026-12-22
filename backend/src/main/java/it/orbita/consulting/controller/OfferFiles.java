package it.orbita.consulting.controller;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import it.orbita.consulting.dto.OfferFile;

/** Risposta HTTP con il PDF di un'offerta. */
final class OfferFiles {

    private OfferFiles() {}

    static ResponseEntity<byte[]> download(OfferFile file) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.name())
                                .build()
                                .toString())
                .body(file.content());
    }
}
