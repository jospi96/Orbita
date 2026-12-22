package it.orbita.marketing.model;

/** Rapporto di un contatto con la newsletter. */
public enum NewsletterStatus {
    /** Mai iscritto: il contatto esiste per i promemoria del carrello. */
    NONE,
    /** Ha chiesto di iscriversi ma non ha ancora confermato dal link nell'email. */
    PENDING,
    SUBSCRIBED,
    UNSUBSCRIBED
}
