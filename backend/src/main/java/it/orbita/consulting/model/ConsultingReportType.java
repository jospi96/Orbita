package it.orbita.consulting.model;

/** Report della consulenza. */
public enum ConsultingReportType {
    MARGIN_BY_PROJECT("Margini per commessa", true),
    MARGIN_BY_CONSULTANT("Margini per consulente", true),
    UTILIZATION("Ore fatturabili", false),
    AVAILABILITY("Consulenti liberi", false);

    private final String title;
    private final boolean costs;

    ConsultingReportType(String title, boolean costs) {
        this.title = title;
        this.costs = costs;
    }

    public String title() {
        return title;
    }

    /** Vero se mostra il costo delle persone, da cui si risale allo stipendio. */
    public boolean showsCosts() {
        return costs;
    }
}
