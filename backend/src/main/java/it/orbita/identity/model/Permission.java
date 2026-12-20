package it.orbita.identity.model;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import it.orbita.tenant.model.ModuleCode;

/** Permessi granulari. I ruoli sono insiemi di permessi (vedi analisi funzionale, sezione Ruoli). */
public enum Permission {
    LOCATIONS_CONFIGURE,
    CATALOG_CONFIGURE,
    STAFF_MANAGE,
    USERS_MANAGE,
    BOOKING_RULES_CONFIGURE,
    AGENDA_VIEW_ALL,
    AGENDA_EDIT_ALL,
    AGENDA_EDIT_OWN,
    BOOKING_REJECT,
    BOOKING_FORCE,
    ABSENCES_MANAGE,
    ABSENCES_REQUEST,
    CUSTOMERS_MANAGE,
    CUSTOMERS_READ,
    /** Catalogo prodotti: marchi, attributi, categorie, prodotti, varianti, import. */
    PRODUCTS_MANAGE(ModuleCode.ECOMMERCE),
    /** Attivazione e configurazione delle estensioni (pagamenti, SDI, marketplace...). */
    EXTENSIONS_MANAGE(ModuleCode.ECOMMERCE);

    private final @Nullable ModuleCode module;

    Permission() {
        this(null);
    }

    Permission(@Nullable ModuleCode module) {
        this.module = module;
    }

    /** Vero se il permesso vale in un'azienda con questi moduli attivi (alcuni servono solo a un modulo). */
    public boolean availableWith(Set<ModuleCode> modules) {
        return module == null || modules.contains(module);
    }
}
