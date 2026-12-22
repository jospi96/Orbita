package it.orbita.marketing.service;

import it.orbita.marketing.dto.MarketingSettingsDto;

/** Impostazioni di newsletter e promemoria. */
public interface MarketingSettingsService {

    MarketingSettingsDto get();

    MarketingSettingsDto update(MarketingSettingsDto request);
}
