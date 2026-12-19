package it.orbita.agenda.dao;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.RecurringSeries;

public interface RecurringSeriesRepository extends JpaRepository<RecurringSeries, UUID> {}
