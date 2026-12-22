package it.orbita.workforce.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import it.orbita.identity.event.MemberRemoved;
import it.orbita.workforce.service.EmployeeService;

/** Tolto un utente dall'azienda, la sua scheda del personale resta ma senza account. */
@Component
class MemberRemovedListener {

    private final EmployeeService employees;

    MemberRemovedListener(EmployeeService employees) {
        this.employees = employees;
    }

    @EventListener
    void on(MemberRemoved event) {
        employees.unlinkAccount(event.userId());
    }
}
