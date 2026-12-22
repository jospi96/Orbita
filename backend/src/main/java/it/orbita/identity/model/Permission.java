package it.orbita.identity.model;

import java.util.Set;

import it.orbita.tenant.model.ModuleCode;

/** Permessi granulari. I ruoli sono insiemi di permessi (vedi analisi funzionale, sezione Ruoli). */
public enum Permission {
    // Senza modulo: valgono in ogni azienda.
    LOCATIONS_CONFIGURE,
    CATALOG_CONFIGURE(ModuleCode.AGENDA),
    STAFF_MANAGE(ModuleCode.AGENDA),
    USERS_MANAGE,
    BOOKING_RULES_CONFIGURE(ModuleCode.AGENDA),
    AGENDA_VIEW_ALL(ModuleCode.AGENDA),
    AGENDA_EDIT_ALL(ModuleCode.AGENDA),
    AGENDA_EDIT_OWN(ModuleCode.AGENDA),
    BOOKING_REJECT(ModuleCode.AGENDA),
    BOOKING_FORCE(ModuleCode.AGENDA),
    ABSENCES_MANAGE(ModuleCode.AGENDA),
    ABSENCES_REQUEST(ModuleCode.AGENDA),
    CUSTOMERS_MANAGE,
    CUSTOMERS_READ,
    /** Catalogo prodotti: marchi, attributi, categorie, prodotti, varianti, import. */
    PRODUCTS_MANAGE(ModuleCode.ECOMMERCE),
    /** Attivazione e configurazione delle estensioni (pagamenti, SDI, marketplace...). */
    EXTENSIONS_MANAGE(ModuleCode.ECOMMERCE),
    /** Magazzino: magazzini, giacenze, movimenti, fornitori e riordino (serve anche alla cassa). */
    INVENTORY_MANAGE(ModuleCode.ECOMMERCE, ModuleCode.CASSA),
    /** Negozio online: insegne, domini, menu, recensioni e footer. */
    STOREFRONT_MANAGE(ModuleCode.ECOMMERCE),
    /** Fatturazione: dati fiscali, sezionali, emissione e invio delle fatture. */
    INVOICES_MANAGE(ModuleCode.ECOMMERCE),
    /** Consultazione ed esportazione di fatture e corrispettivi. */
    INVOICES_READ(ModuleCode.ECOMMERCE),
    /** Statistiche, report di vendita e margini, esportazioni e invii programmati. */
    REPORTS_VIEW(ModuleCode.ECOMMERCE),
    /** Newsletter, iscritti e promemoria dei carrelli abbandonati. */
    MARKETING_MANAGE(ModuleCode.MARKETING),
    /** API pubblica, webhook, marketplace e cataloghi esterni. */
    INTEGRATIONS_MANAGE(ModuleCode.ECOMMERCE);

    /** Moduli che rendono disponibile il permesso; vuoto = sempre disponibile. */
    private final Set<ModuleCode> modules;

    Permission(ModuleCode... modules) {
        this.modules = Set.of(modules);
    }

    /** Vero se il permesso vale in un'azienda con questi moduli attivi (alcuni servono solo a certi moduli). */
    public boolean availableWith(Set<ModuleCode> active) {
        return modules.isEmpty() || modules.stream().anyMatch(active::contains);
    }
}
