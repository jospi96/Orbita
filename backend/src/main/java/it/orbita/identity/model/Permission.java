package it.orbita.identity.model;

import java.util.EnumSet;
import java.util.Set;

import it.orbita.tenant.model.ModuleCode;

/** Permessi granulari. I ruoli sono insiemi di permessi (vedi analisi funzionale, sezione Ruoli). */
public enum Permission {
    // Le sedi con i loro orari si configurano solo nella gestione del salone.
    LOCATIONS_CONFIGURE(ModuleCode.AGENDA),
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
    /** Richieste di assistenza dei clienti, dal negozio e dal salone. */
    SUPPORT_MANAGE,
    /**
     * Catalogo prodotti: marchi, attributi, categorie, prodotti, varianti, import. Con Gestione personale serve
     * a descrivere le dotazioni, anche senza negozio.
     */
    PRODUCTS_MANAGE(ModuleCode.ECOMMERCE, ModuleCode.PERSONNEL),
    /** Attivazione e configurazione delle estensioni (pagamenti, SDI, marketplace...). */
    EXTENSIONS_MANAGE(ModuleCode.ECOMMERCE),
    /** Magazzino: magazzini, giacenze, movimenti, fornitori e riordino (serve anche a cassa e dotazioni). */
    INVENTORY_MANAGE(ModuleCode.ECOMMERCE, ModuleCode.CASSA, ModuleCode.PERSONNEL),
    /** Configurazione del negozio online: insegne, domini, menu, spedizioni, ritiro, stati e regole IVA. */
    STOREFRONT_MANAGE(ModuleCode.ECOMMERCE),
    /** Fatturazione: dati fiscali, sezionali, emissione e invio delle fatture. */
    INVOICES_MANAGE(ModuleCode.ECOMMERCE, ModuleCode.CONSULTING),
    /** Consultazione ed esportazione di fatture e corrispettivi. */
    INVOICES_READ(ModuleCode.ECOMMERCE, ModuleCode.CONSULTING),
    /** Statistiche, report di vendita e margini, esportazioni e invii programmati. */
    REPORTS_VIEW(ModuleCode.ECOMMERCE),
    /** Newsletter, iscritti e promemoria dei carrelli abbandonati. */
    MARKETING_MANAGE(ModuleCode.MARKETING),
    /** API pubblica, webhook, marketplace e cataloghi esterni. */
    INTEGRATIONS_MANAGE(ModuleCode.ECOMMERCE),
    /** Ordini del negozio: evasione, spedizioni, pagamenti, resi e rimborsi. */
    ORDERS_MANAGE(ModuleCode.ECOMMERCE),
    /** Preventivi con link di acquisto. */
    QUOTES_MANAGE(ModuleCode.ECOMMERCE),
    /** Codici sconto e promozioni. */
    DISCOUNTS_MANAGE(ModuleCode.ECOMMERCE),
    /** Gestione personale: schede delle persone, senza dati economici. */
    PERSONNEL_MANAGE(ModuleCode.PERSONNEL),
    /** Contratti, stipendi, costo del lavoro e contratti nazionali. */
    SALARIES_MANAGE(ModuleCode.PERSONNEL),
    /** Cedolini: regole, voci di paga e calcolo del mese. */
    PAYROLL_MANAGE(ModuleCode.PERSONNEL),
    /** Area personale: i propri cedolini pubblicati. */
    PAYSLIPS_OWN(ModuleCode.PERSONNEL),
    /** Area personale: le proprie ferie e i propri permessi. */
    ABSENCES_OWN(ModuleCode.PERSONNEL),
    /** Approva ore, assenze e richieste di dotazioni di chi dipende da se'. */
    TEAM_APPROVE(ModuleCode.PERSONNEL),
    /** Area personale: le proprie richieste di hardware e licenze e quello che si ha in uso. */
    EQUIPMENT_OWN(ModuleCode.PERSONNEL),
    /** Consegna e ritiro delle dotazioni, licenze e articoli che si possono chiedere. */
    EQUIPMENT_MANAGE(ModuleCode.PERSONNEL),
    /** Secondo via libera alle richieste sopra il limite di spesa, e il limite stesso. */
    EQUIPMENT_AUTHORIZE(ModuleCode.PERSONNEL),
    /** Area personale: le proprie trasferte e note spese. */
    EXPENSES_OWN(ModuleCode.PERSONNEL),
    /** Rimborso delle note spese approvate e regole su indennita' e chilometri. */
    EXPENSES_MANAGE(ModuleCode.PERSONNEL),
    /** Consulenza: aziende clienti, offerte, commesse e tariffe. Non mostra gli stipendi. */
    CONSULTING_MANAGE(ModuleCode.CONSULTING),
    /** Come sopra, ma solo offerte e commesse del proprio gruppo e senza le impostazioni. */
    CONSULTING_LEAD(ModuleCode.CONSULTING),
    /** Fatture ai clienti dalle ore approvate, con le tariffe, e richieste di conferma delle ore. */
    CONSULTING_BILLING(ModuleCode.CONSULTING),
    /** Area personale: le proprie ore sulle commesse. */
    TIMESHEET_OWN(ModuleCode.CONSULTING);

    /** Permessi gia' previsti ma senza ancora una funzione che li controlli: non si propongono nei profili. */
    private static final Set<Permission> NOT_IN_USE =
            Set.of(BOOKING_RULES_CONFIGURE, ABSENCES_MANAGE, ABSENCES_REQUEST, CUSTOMERS_MANAGE, CUSTOMERS_READ);

    /** Moduli che rendono disponibile il permesso; vuoto = sempre disponibile. */
    private final Set<ModuleCode> modules;

    Permission(ModuleCode... modules) {
        this.modules = Set.of(modules);
    }

    /** Vero se il permesso vale in un'azienda con questi moduli attivi (alcuni servono solo a certi moduli). */
    public boolean availableWith(Set<ModuleCode> active) {
        return modules.isEmpty() || modules.stream().anyMatch(active::contains);
    }

    /** Vero se il permesso dipende da un modulo, cioe' non vale in ogni azienda. */
    public boolean moduleSpecific() {
        return !modules.isEmpty();
    }

    /** Vero se il permesso si puo' scegliere in un profilo personalizzato. */
    public boolean assignable() {
        return !NOT_IN_USE.contains(this);
    }

    /** I permessi indicati piu' quelli senza cui non servirebbero, per esempio modificare senza vedere. */
    public static Set<Permission> withImplied(Set<Permission> chosen) {
        Set<Permission> all = EnumSet.noneOf(Permission.class);
        all.addAll(chosen);
        chosen.forEach(permission -> all.addAll(permission.implied()));
        return all;
    }

    private Set<Permission> implied() {
        return switch (this) {
            case AGENDA_EDIT_ALL, BOOKING_REJECT -> Set.of(AGENDA_VIEW_ALL);
            case INVOICES_MANAGE, CONSULTING_BILLING -> Set.of(INVOICES_READ);
            case SALARIES_MANAGE -> Set.of(PERSONNEL_MANAGE);
            case PAYROLL_MANAGE -> Set.of(PERSONNEL_MANAGE, SALARIES_MANAGE);
            default -> Set.of();
        };
    }
}
