/**
 * Shared kernel: infrastruttura comune a tutti i moduli (multi-tenancy, base entity, errori web).
 * Modulo "open": tutti i moduli possono usarne i sotto-package.
 */
@org.springframework.modulith.ApplicationModule(type = org.springframework.modulith.ApplicationModule.Type.OPEN)
package it.crm.shared;
