package it.orbita.report.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.report.entity.ReportSchedule;

public interface ReportScheduleRepository extends JpaRepository<ReportSchedule, UUID> {

    List<ReportSchedule> findAllByOrderByCreatedAtAsc();

    /** Invii da fare: righe [tenant, invio]. Senza filtro sul tenant. */
    @Query("select s.tenantId, s.id from ReportSchedule s where s.enabled = true and s.nextRunOn <= :today")
    List<Object[]> due(@Param("today") LocalDate today);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ReportSchedule s where s.id = :id")
    Optional<ReportSchedule> lockById(@Param("id") UUID id);
}
