package it.orbita.agenda.service.impl;

import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.entity.Appointment;
import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.helpdesk.dto.SupportReference;
import it.orbita.helpdesk.model.SupportTopic;
import it.orbita.helpdesk.service.SupportReferenceService;
import it.orbita.tenant.service.LocationService;

/** Appuntamenti su cui il cliente puo' chiedere assistenza: gli stessi che vede nel suo account. */
@Service
@Transactional(readOnly = true)
class AppointmentSupportReferenceServiceImpl implements SupportReferenceService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'alle' HH:mm");

    private final CustomerAppointmentServiceImpl appointments;
    private final LocationService locations;

    AppointmentSupportReferenceServiceImpl(CustomerAppointmentServiceImpl appointments, LocationService locations) {
        this.appointments = appointments;
        this.locations = locations;
    }

    @Override
    public SupportTopic topic() {
        return SupportTopic.APPOINTMENT;
    }

    @Override
    public Optional<SupportReference> find(CustomerIdentity customer, String reference) {
        UUID id;
        try {
            id = UUID.fromString(reference);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        return appointments.own(customer, id).map(found -> new SupportReference(found.getId(), label(found)));
    }

    private String label(Appointment appointment) {
        return "Appuntamento del "
                + DATE.format(appointment
                        .getStartsAt()
                        .atZone(locations.get(appointment.getLocationId()).zone()));
    }
}
