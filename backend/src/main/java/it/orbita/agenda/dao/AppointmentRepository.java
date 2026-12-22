package it.orbita.agenda.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.agenda.entity.Appointment;
import it.orbita.agenda.model.AppointmentStatus;

/** Appuntamenti: ricerche per controllo delle sovrapposizioni e per l'agenda dello staff. */
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    /** Appuntamenti dell'operatore con uno degli stati indicati che si sovrappongono a [from, to). */
    List<Appointment> findByOperatorIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(
            UUID operatorId, Collection<AppointmentStatus> statuses, Instant to, Instant from);

    /** Appuntamenti prenotati con l'account o intestati a uno dei clienti indicati, dal piu' lontano. */
    @Query("""
            select a from Appointment a
            where a.accountId = :accountId or a.customerId in :customerIds
            order by a.startsAt desc
            """)
    List<Appointment> ofAccount(
            @Param("accountId") UUID accountId, @Param("customerIds") Collection<UUID> customerIds, Limit limit);

    /** Appuntamenti della sede con uno degli stati indicati che si sovrappongono a [from, to). */
    List<Appointment> findByLocationIdAndStatusInAndStartsAtBeforeAndEndsAtAfterOrderByStartsAtAsc(
            UUID locationId, Collection<AppointmentStatus> statuses, Instant to, Instant from);

    boolean existsByOperatorIdAndStatusInAndEndsAtAfter(
            UUID operatorId, Collection<AppointmentStatus> statuses, Instant from);

    boolean existsByLocationIdAndStatusInAndEndsAtAfter(
            UUID locationId, Collection<AppointmentStatus> statuses, Instant from);
}
