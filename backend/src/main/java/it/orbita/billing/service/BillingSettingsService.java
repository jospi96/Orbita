package it.orbita.billing.service;

import java.util.List;
import java.util.UUID;

import it.orbita.billing.dto.BillingSettingsDto;
import it.orbita.billing.dto.BillingSettingsResponse;
import it.orbita.billing.dto.SeriesRequest;
import it.orbita.billing.dto.SeriesResponse;
import it.orbita.extension.dto.ExtensionResponse;
import it.orbita.extension.dto.UpdateExtensionRequest;

/** Dati fiscali, regole e sezionali dell'azienda. */
public interface BillingSettingsService {

    BillingSettingsResponse get();

    /** La prima volta crea anche un sezionale per le fatture e uno per le note di credito. */
    BillingSettingsResponse update(BillingSettingsDto request);

    List<SeriesResponse> series();

    SeriesResponse createSeries(SeriesRequest request);

    SeriesResponse updateSeries(UUID id, SeriesRequest request);

    /** Elimina un sezionale mai usato; ne deve restare almeno uno valido per tutte le insegne. */
    void deleteSeries(UUID id);

    /** Intermediari per lo SDI, con lo stato e i parametri dell'azienda. */
    List<ExtensionResponse> providers();

    ExtensionResponse updateProvider(String code, UpdateExtensionRequest request);
}
