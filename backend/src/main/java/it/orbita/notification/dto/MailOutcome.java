package it.orbita.notification.dto;

/** Esito delle email di un oggetto: in coda, spedite, non riuscite. */
public record MailOutcome(long pending, long sent, long failed) {

    public static final MailOutcome NONE = new MailOutcome(0, 0, 0);
}
