package it.orbita.agenda.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import it.orbita.agenda.service.StaffMemberService;
import it.orbita.identity.event.MemberRemoved;

/**
 * Chi lascia l'azienda lascia anche l'agenda. Sincrono di proposito: vale insieme alla rimozione, cosi'
 * nessuno puo' prenotarlo nel frattempo.
 */
@Component
class StaffMemberListener {

    private final StaffMemberService staff;

    StaffMemberListener(StaffMemberService staff) {
        this.staff = staff;
    }

    @EventListener
    void on(MemberRemoved event) {
        staff.onMemberRemoved(event.userId());
    }
}
