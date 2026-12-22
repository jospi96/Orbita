package it.orbita.consulting.service;

import java.util.List;

import it.orbita.consulting.dto.ConsultantOption;
import it.orbita.consulting.dto.ConsultingSettingsDto;

/** Valori proposti per le offerte e persone da assegnare. */
public interface ConsultingSettingsService {

    ConsultingSettingsDto get();

    ConsultingSettingsDto update(ConsultingSettingsDto request);

    /** Persone di Gestione personale, senza dati economici. */
    List<ConsultantOption> consultants();
}
