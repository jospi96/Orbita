package it.orbita.billing.controller;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import it.orbita.billing.dto.BillingFile;

/** Risposte HTTP con un file da scaricare. */
final class BillingFiles {

    private BillingFiles() {}

    static ResponseEntity<byte[]> download(BillingFile file) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.name())
                                .build()
                                .toString())
                .body(file.content());
    }
}
