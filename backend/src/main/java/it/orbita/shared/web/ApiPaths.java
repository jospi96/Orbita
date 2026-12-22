package it.orbita.shared.web;

/** Prefissi delle API REST. Le API sono versionate nel path. */
public final class ApiPaths {

    public static final String API_V1 = "/api/v1";
    public static final String PLATFORM = API_V1 + "/platform";
    public static final String AGENDA = API_V1 + "/agenda";
    public static final String AUTH = API_V1 + "/auth";
    /** Impostazioni della piattaforma: solo super admin. */
    public static final String ADMIN = API_V1 + "/admin";
    /** Tema e immagini: pubblici, il salone e' facoltativo. */
    public static final String APPEARANCE = API_V1 + "/appearance";

    /** Estensioni attivabili per azienda. */
    public static final String EXTENSIONS = API_V1 + "/extensions";
    /** Catalogo prodotti dell'azienda. */
    public static final String CATALOG = API_V1 + "/catalog";

    public static final String INVENTORY = API_V1 + "/inventory";

    /** Vetrina pubblica: il tenant si ricava dal dominio della richiesta. */
    public static final String SHOP = API_V1 + "/shop";
    /** Gestione del negozio online (insegne, domini, menu, recensioni). */
    public static final String SHOP_ADMIN = API_V1 + "/shop-admin";

    /** Fatture, corrispettivi e invio allo SDI. */
    public static final String BILLING = API_V1 + "/billing";

    /** Statistiche, report ed esportazioni. */
    public static final String REPORTS = API_V1 + "/reports";

    /** Newsletter, iscritti e carrelli abbandonati. */
    public static final String MARKETING = API_V1 + "/marketing";

    /** Chiavi dell'API pubblica e webhook. */
    public static final String INTEGRATIONS = API_V1 + "/integrations";

    /** Marketplace e cataloghi esterni. */
    public static final String MARKETPLACE = API_V1 + "/marketplace";

    /** Chiamate degli altri programmi con una chiave dell'azienda: non passa dal token dello staff. */
    public static final String PUBLIC_API = "/api/public/v1";

    /** Cataloghi letti da Google e Meta, a un indirizzo segreto. */
    public static final String FEEDS = "/api/public/feeds";

    /** Registro attivita' dell'azienda corrente. */
    public static final String ACTIVITY = API_V1 + "/activity";

    /** Area del cliente (account, appuntamenti, ordini, assistenza): niente token dello staff. */
    public static final String CUSTOMER_AREA = API_V1 + "/customer-area";

    /** Richieste di assistenza dei clienti, gestite dallo staff. */
    public static final String SUPPORT = API_V1 + "/support";

    /** Gestione personale: persone, contratti e costo del lavoro. */
    public static final String WORKFORCE = API_V1 + "/workforce";

    /** Cedolini: regole, voci di paga e calcolo dal lordo al netto. */
    public static final String PAYROLL = API_V1 + "/payroll";

    /** Consulenza: aziende clienti, offerte e commesse. */
    public static final String CONSULTING = API_V1 + "/consulting";

    /** Offerta aperta dal cliente con il link segreto. */
    public static final String PUBLIC_OFFERS = "/api/public/offers";

    /** Ore da confermare, aperte dal cliente con il link segreto. */
    public static final String PUBLIC_HOURS = "/api/public/hours";

    public static final String MEDIA = API_V1 + "/media";

    private ApiPaths() {}
}
