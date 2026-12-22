package it.orbita.shared.web;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import it.orbita.shared.table.TableFile;

/** File da scaricare come risposta. */
public final class FileResponses {

    private FileResponses() {}

    public static ResponseEntity<byte[]> attachment(TableFile file) {
        return attachment(file.name(), MediaType.parseMediaType(file.mediaType()), file.content());
    }

    public static ResponseEntity<byte[]> attachment(String name, MediaType type, byte[] content) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name).build().toString())
                .body(content);
    }
}
