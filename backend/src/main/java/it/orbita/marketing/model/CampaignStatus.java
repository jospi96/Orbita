package it.orbita.marketing.model;

/** Vita di una newsletter: si modifica solo finche' e' una bozza. */
public enum CampaignStatus {
    DRAFT,
    SCHEDULED,
    SENDING,
    SENT,
    CANCELLED
}
