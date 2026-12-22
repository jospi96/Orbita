package it.orbita.report.model;

import java.util.Locale;

/** Report disponibili. */
public enum ReportType {
    SALES_BY_PERIOD("Vendite per periodo", Scope.PERIOD),
    SALES_BY_PRODUCT("Vendite per prodotto", Scope.PERIOD),
    SALES_BY_CATEGORY("Vendite per categoria", Scope.PERIOD),
    SALES_BY_BRAND("Vendite per marchio", Scope.PERIOD),
    SALES_BY_CHANNEL("Vendite per canale", Scope.PERIOD),
    SALES_BY_COUNTRY("Vendite per paese", Scope.PERIOD),
    MARGIN_BY_PRODUCT("Margini per prodotto", Scope.PERIOD),
    MARGIN_BY_ORDER("Margini per ordine", Scope.PERIOD),
    STOCK_VALUE("Valore del magazzino", Scope.NOW),
    /** Merce ferma: {@code days} dice da quanti giorni non si vende. */
    STALE_PRODUCTS("Prodotti fermi", Scope.DAYS),
    LOW_STOCK("Prodotti sotto scorta", Scope.NOW),
    /** Lotti che scadono entro {@code days} giorni, compresi quelli gia' scaduti. */
    EXPIRING_LOTS("Lotti in scadenza", Scope.DAYS);

    /** Che cosa delimita il report: un periodo, la situazione di oggi o un numero di giorni. */
    public enum Scope {
        PERIOD,
        NOW,
        DAYS
    }

    private final String title;
    private final Scope scope;

    ReportType(String title, Scope scope) {
        this.title = title;
        this.scope = scope;
    }

    public String title() {
        return title;
    }

    public Scope scope() {
        return scope;
    }

    /** Nome del file esportato, senza estensione. */
    public String fileName() {
        return title.toLowerCase(Locale.ITALIAN).replace(' ', '-');
    }
}
