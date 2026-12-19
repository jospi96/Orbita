package it.crm.agenda.booking;

import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.crm.agenda.AppointmentCancelled;

/**
 * Quando un appuntamento viene disdetto, avvisa il primo cliente in lista d'attesa per quel giorno/fascia.
 * I listener asincroni girano senza tenant nel contesto (tenant ROOT): filtrare sempre per sede/tenant.
 * TODO: pubblicare un evento WaitingListSlotFreed consumato dal modulo notifiche.
 */
@Component
class WaitingListListener {

    private static final Logger log = LoggerFactory.getLogger(WaitingListListener.class);

    private final WaitingListRepository waitingList;

    WaitingListListener(WaitingListRepository waitingList) {
        this.waitingList = waitingList;
    }

    @ApplicationModuleListener
    void on(AppointmentCancelled event) {
        ZoneId zone = ZoneId.of("Europe/Rome"); // TODO: fuso della sede
        var start = event.startsAt().atZone(zone);
        waitingList.findByLocationIdAndWantedDateAndStatusOrderByCreatedAtAsc(event.locationId(),
                start.toLocalDate(), WaitingListEntry.Status.WAITING).stream()
                .filter(e -> e.covers(start.toLocalTime()))
                .findFirst()
                .ifPresent(e -> {
                    e.markNotified();
                    log.info("Slot liberato: avvisare il cliente {} in lista d'attesa", e.getCustomerId());
                });
    }
}
