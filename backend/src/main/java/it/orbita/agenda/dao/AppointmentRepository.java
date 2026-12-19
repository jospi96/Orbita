package it.orbita.agenda.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.Appointment;
import it.orbita.agenda.model.AppointmentStatus;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    /** Appuntamenti dell'operatore con uno degli stati indicati che si sovrappongono a [from, to). */
    List<Appointment> findByOperatorIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(
            UUID operatorId, Collection<AppointmentStatus> statuses, Instant to, Instant from);

    /** Appuntamenti della sede con uno degli stati indicati che si sovrappongono a [from, to). */
    List<Appointment> findByLocationIdAndStatusInAndStartsAtBeforeAndEndsAtAfterOrderByStartsAtAsc(
            UUID locationId, Collection<AppointmentStatus> statuses, Instant to, Instant from);
}
