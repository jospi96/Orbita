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

    /** Registro attivita' dell'azienda corrente. */
    public static final String ACTIVITY = API_V1 + "/activity";

    public static final String MEDIA = API_V1 + "/media";

    private ApiPaths() {}
}
