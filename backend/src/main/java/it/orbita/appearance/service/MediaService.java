package it.orbita.appearance.service;

import java.util.UUID;

import it.orbita.appearance.dto.MediaContent;
import it.orbita.appearance.dto.MediaResponse;
import it.orbita.appearance.dto.MediaUpload;

/** Immagini del tema: caricamento con controllo di formato e dimensione, lettura pubblica. */
public interface MediaService {

    /** Salva un'immagine dopo aver controllato dimensione, formato reale e tipo (logo, favicon, copertina). */
    MediaResponse upload(MediaUpload upload);

    /** Byte e tipo dell'immagine, per servirla al browser. */
    MediaContent load(UUID id);
}
