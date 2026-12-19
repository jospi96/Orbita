package it.orbita.appearance.service.impl;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.appearance.config.MediaProperties;
import it.orbita.appearance.dao.MediaAssetRepository;
import it.orbita.appearance.dto.MediaContent;
import it.orbita.appearance.dto.MediaResponse;
import it.orbita.appearance.dto.MediaUpload;
import it.orbita.appearance.entity.MediaAsset;
import it.orbita.appearance.exception.AppearanceErrorCode;
import it.orbita.appearance.service.MediaService;
import it.orbita.appearance.storage.MediaStorage;
import it.orbita.appearance.util.ImageFormats;
import it.orbita.shared.activity.ActivityRecorded;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;
import it.orbita.shared.web.ApiPaths;

/** Caricamento delle immagini: controlla dimensione e formato reale prima di salvarle. */
@Service
@Transactional(readOnly = true)
class MediaServiceImpl implements MediaService {

    private final MediaAssetRepository assets;
    private final MediaStorage storage;
    private final MediaProperties properties;
    private final ApplicationEventPublisher events;

    MediaServiceImpl(
            MediaAssetRepository assets,
            MediaStorage storage,
            MediaProperties properties,
            ApplicationEventPublisher events) {
        this.assets = assets;
        this.storage = storage;
        this.properties = properties;
        this.events = events;
    }

    @Override
    @Transactional
    public MediaResponse upload(MediaUpload upload) {
        if (upload.bytes().length > properties.maxSize().toBytes()) {
            throw new BusinessRuleException(
                    AppearanceErrorCode.IMAGE_TOO_LARGE,
                    "Immagine troppo grande: massimo " + properties.maxSize().toKilobytes() + " KB");
        }
        String contentType = ImageFormats.detect(upload.bytes(), upload.kind())
                .orElseThrow(() -> new BusinessRuleException(
                        AppearanceErrorCode.UNSUPPORTED_IMAGE, "Formato non ammesso: usare PNG, JPEG o WebP"));
        String key = (upload.tenantId() == null ? "platform" : upload.tenantId().toString()) + "/" + UUID.randomUUID();
        storage.store(key, upload.bytes());
        MediaAsset asset = assets.save(new MediaAsset(
                upload.tenantId(),
                upload.kind(),
                contentType,
                upload.bytes().length,
                key,
                Strings.trimToNull(upload.filename())));
        events.publishEvent(new ActivityRecorded(
                "MEDIA_UPLOADED", "Caricata un'immagine (" + upload.kind() + ")", upload.tenantId()));
        return toResponse(asset);
    }

    @Override
    public MediaContent load(UUID id) {
        MediaAsset asset = assets.findById(id).orElseThrow(() -> new ResourceNotFoundException("Immagine", id));
        return new MediaContent(asset.getContentType(), storage.load(asset.getStorageKey()));
    }

    static String url(UUID id) {
        return ApiPaths.MEDIA + "/" + id;
    }

    private static MediaResponse toResponse(MediaAsset asset) {
        return new MediaResponse(
                asset.getId(),
                asset.getTenantId(),
                asset.getKind(),
                asset.getContentType(),
                asset.getSizeBytes(),
                url(asset.getId()));
    }
}
