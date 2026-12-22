package it.orbita.notification.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.notification.entity.Notification;
import it.orbita.notification.model.NotificationStatus;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
            NotificationStatus status, Instant now);

    List<Notification> findByAppointmentIdAndStatus(UUID appointmentId, NotificationStatus status);

    /** Quanti messaggi per oggetto e stato: righe [oggetto, stato, numero]. */
    @Query("""
            select n.referenceId, n.status, count(n) from Notification n
            where n.referenceId in :references
            group by n.referenceId, n.status
            """)
    List<Object[]> outcomes(@Param("references") Collection<UUID> references);

    List<Notification> findByAppointmentIdOrderByScheduledAtAsc(UUID appointmentId);
}
