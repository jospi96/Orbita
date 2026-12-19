package it.orbita.agenda.service;

import it.orbita.tenant.model.Sector;

/** Carica nel tenant corrente categorie, competenze e servizi di partenza del suo settore (UC-12). */
public interface SectorTemplateService {

    void apply(Sector sector);
}
