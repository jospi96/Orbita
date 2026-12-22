package it.orbita.agenda.service.impl;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.AppointmentRepository;
import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.tenant.service.LocationUsage;

/** Una sede con appuntamenti futuri non si chiude: sparirebbero dall'agenda. */
@Service
@Transactional(readOnly = true)
class LocationAppointmentsServiceImpl implements LocationUsage {

    private final AppointmentRepository appointments;
    private final Clock clock;

    LocationAppointmentsServiceImpl(AppointmentRepository appointments, Clock clock) {
        this.appointments = appointments;
        this.clock = clock;
    }

    @Override
    public void requireClosable(UUID locationId) {
        if (appointments.existsByLocationIdAndStatusInAndEndsAtAfter(
                locationId, StaffMemberServiceImpl.UPCOMING, clock.instant())) {
            throw new BusinessRuleException(
                    AgendaErrorCode.LOCATION_HAS_APPOINTMENTS,
                    "La sede ha ancora appuntamenti futuri: spostali o disdicili prima");
        }
    }
}
