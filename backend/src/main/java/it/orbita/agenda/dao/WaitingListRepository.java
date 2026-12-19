package it.orbita.agenda.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.WaitingListEntry;
import it.orbita.agenda.model.WaitingListStatus;

public interface WaitingListRepository extends JpaRepository<WaitingListEntry, UUID> {

    List<WaitingListEntry> findByLocationIdAndWantedDateAndStatusOrderByCreatedAtAsc(
            UUID locationId, LocalDate wantedDate, WaitingListStatus status);
}
