/**
 * Shared kernel: infrastruttura comune a tutti i moduli (entita' base, multi-tenancy, eccezioni,
 * gestione errori HTTP, utility). Modulo "open": tutti i moduli possono usarne i sotto-package.
 */
@ApplicationModule(type = ApplicationModule.Type.OPEN, displayName = "Shared kernel")
package it.orbita.shared;

import org.springframework.modulith.ApplicationModule;
