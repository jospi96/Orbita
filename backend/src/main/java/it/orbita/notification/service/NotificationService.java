package it.orbita.notification.service;

import it.orbita.agenda.event.AppointmentBooked;
import it.orbita.agenda.event.AppointmentCancelled;
import it.orbita.agenda.event.AppointmentRejected;
import it.orbita.agenda.event.AppointmentRescheduled;
import it.orbita.customer.event.CustomerMessageRequested;
import it.orbita.ecommerce.event.ShopMessageRequested;

/** Programmazione e invio delle notifiche ai clienti finali. */
public interface NotificationService {

    /** Conferma immediata, richiesta di riconferma N giorni prima e promemoria la mattina stessa. */
    void scheduleForBooking(AppointmentBooked event);

    /** Avvisa del nuovo orario e sposta i promemoria. */
    void handleReschedule(AppointmentRescheduled event);

    /** Annulla i promemoria in coda e avvisa il cliente del rifiuto. */
    void handleRejection(AppointmentRejected event);

    /** Annulla i promemoria in coda e avvisa il cliente della disdetta. */
    void handleCancellation(AppointmentCancelled event);

    /** Mette in coda, un canale alla volta, un messaggio gia' scritto dal negozio online. */
    void queueShopMessage(ShopMessageRequested event);

    /** Mette in coda un'email gia' scritta dell'area cliente. */
    void queueCustomerMessage(CustomerMessageRequested event);

    /**
     * Invia le notifiche scadute.
     *
     * @return quante notifiche sono state elaborate
     */
    int dispatchDue();
}
