package it.orbita.notification.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.notification.entity.Notification;
import it.orbita.notification.model.NotificationStatus;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
            NotificationStatus status, Instant now);

    List<Notification> findByAppointmentIdAndStatus(UUID appointmentId, NotificationStatus status);

    List<Notification> findByAppointmentIdOrderByScheduledAtAsc(UUID appointmentId);
}
