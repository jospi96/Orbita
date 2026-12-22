package it.orbita.consulting.service;

import java.util.List;

import it.orbita.consulting.dto.ActivityDto;
import it.orbita.consulting.dto.ConsultantOption;
import it.orbita.consulting.dto.ConsultingSettingsDto;

/** Valori proposti per le offerte e persone da assegnare. */
public interface ConsultingSettingsService {

    ConsultingSettingsDto get();

    ConsultingSettingsDto update(ConsultingSettingsDto request);

    /** Persone di Gestione personale, senza dati economici. */
    List<ConsultantOption> consultants();

    /** Attivita' interne, in ordine alfabetico. */
    List<ActivityDto> activities();

    /** Aggiunge le nuove e aggiorna le altre; quelle non citate restano come sono. */
    List<ActivityDto> updateActivities(List<ActivityDto> request);
}
