package it.orbita.product.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.CatalogSettingsRepository;
import it.orbita.product.dto.CatalogSettingsRequest;
import it.orbita.product.dto.CatalogSettingsResponse;
import it.orbita.product.entity.CatalogSettings;
import it.orbita.product.service.CatalogSettingsService;

/** Lingue del catalogo: la riga si crea alla prima modifica. */
@Service
@Transactional(readOnly = true)
class CatalogSettingsServiceImpl implements CatalogSettingsService {

    private final CatalogSettingsRepository settings;

    CatalogSettingsServiceImpl(CatalogSettingsRepository settings) {
        this.settings = settings;
    }

    @Override
    public CatalogSettingsResponse get() {
        return toResponse(settings.findFirstByOrderByCreatedAtAsc().orElseGet(CatalogSettings::defaults));
    }

    @Override
    @Transactional
    public CatalogSettingsResponse update(CatalogSettingsRequest request) {
        CatalogSettings current = settings.findFirstByOrderByCreatedAtAsc().orElseGet(CatalogSettings::defaults);
        current.update(request.defaultLanguage(), request.languages());
        return toResponse(settings.save(current));
    }

    private static CatalogSettingsResponse toResponse(CatalogSettings settings) {
        return new CatalogSettingsResponse(settings.getDefaultLanguage(), settings.getLanguages());
    }
}
