package it.crm.agenda.booking;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecurringSeriesRepository extends JpaRepository<RecurringSeries, UUID> {
}
