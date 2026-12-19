package it.orbita.agenda.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.agenda.event.AppointmentCancelled;
import it.orbita.agenda.service.WaitingListService;

/**
 * Alla disdetta di un appuntamento avvisa il primo cliente in lista d'attesa per quel giorno e fascia.
 * I listener asincroni girano senza tenant nel contesto (tenant ROOT): le query filtrano per sede.
 */
@Component
class WaitingListListener {

    private static final Logger log = LoggerFactory.getLogger(WaitingListListener.class);

    private final WaitingListService waitingList;

    WaitingListListener(WaitingListService waitingList) {
        this.waitingList = waitingList;
    }

    @ApplicationModuleListener
    void on(AppointmentCancelled event) {
        // Prossimo passo: pubblicare WaitingListSlotFreed e farlo notificare dal modulo Notifiche.
        waitingList
                .notifyFirstWaiting(event.locationId(), event.startsAt())
                .ifPresent(customerId ->
                        log.info("Slot liberato: da avvisare il cliente {} in lista d'attesa", customerId));
    }
}
