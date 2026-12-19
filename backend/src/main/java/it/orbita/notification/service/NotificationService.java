package it.orbita.notification.service;

import it.orbita.agenda.event.AppointmentBooked;
import it.orbita.agenda.event.AppointmentCancelled;
import it.orbita.agenda.event.AppointmentRejected;

/** Programmazione e invio delle notifiche ai clienti finali. */
public interface NotificationService {

    /** Conferma immediata, richiesta di riconferma N giorni prima e promemoria la mattina stessa. */
    void scheduleForBooking(AppointmentBooked event);

    /** Annulla i promemoria in coda e avvisa il cliente del rifiuto. */
    void handleRejection(AppointmentRejected event);

    /** Annulla i promemoria in coda e avvisa il cliente della disdetta. */
    void handleCancellation(AppointmentCancelled event);

    /**
     * Invia le notifiche scadute.
     *
     * @return quante notifiche sono state elaborate
     */
    int dispatchDue();
}
