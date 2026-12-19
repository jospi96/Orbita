package it.crm.agenda.booking;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    /** Appuntamenti dell'operatore che si sovrappongono a [from, to). */
    List<Appointment> findByOperatorIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(UUID operatorId,
            Collection<AppointmentStatus> statuses, Instant to, Instant from);
}
