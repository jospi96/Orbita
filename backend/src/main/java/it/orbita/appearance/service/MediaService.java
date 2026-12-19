package it.orbita.appearance.service;

import java.util.UUID;

import it.orbita.appearance.dto.MediaContent;
import it.orbita.appearance.dto.MediaResponse;
import it.orbita.appearance.dto.MediaUpload;

/** Immagini del tema: caricamento con controllo di formato e dimensione, lettura pubblica. */
public interface MediaService {

    MediaResponse upload(MediaUpload upload);

    MediaContent load(UUID id);
}
