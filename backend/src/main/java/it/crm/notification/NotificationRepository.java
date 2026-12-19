package it.crm.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(Notification.Status status,
            Instant now);

    List<Notification> findByAppointmentIdAndStatus(UUID appointmentId, Notification.Status status);
}
