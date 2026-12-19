package it.crm.agenda.booking;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WaitingListRepository extends JpaRepository<WaitingListEntry, UUID> {
    List<WaitingListEntry> findByLocationIdAndWantedDateAndStatusOrderByCreatedAtAsc(UUID locationId,
            LocalDate wantedDate, WaitingListEntry.Status status);
}
