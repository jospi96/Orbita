package it.orbita.consulting.dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.consulting.entity.Timesheet;
import it.orbita.consulting.model.TimesheetStatus;

public interface TimesheetRepository extends JpaRepository<Timesheet, UUID> {

    Optional<Timesheet> findByEmployeeIdAndMonth(UUID employeeId, LocalDate month);

    /** Ore mandate di queste persone: quelle in attesa sempre, le altre dal mese indicato. */
    @Query("select distinct t from Timesheet t left join fetch t.entries where t.employeeId in :people"
            + " and t.status in :statuses and (t.status = :waiting or t.month >= :since) order by t.month desc")
    List<Timesheet> findSent(
            @Param("people") Collection<UUID> people,
            @Param("statuses") Collection<TimesheetStatus> statuses,
            @Param("waiting") TimesheetStatus waiting,
            @Param("since") LocalDate since);

    /** Ore per riga di commessa, nei mesi con uno di questi stati. */
    @Query("select e.projectLineId as lineId, sum(e.hours) as hours from Timesheet t join t.entries e"
            + " where t.status in :statuses and e.projectLineId is not null group by e.projectLineId")
    List<LineHours> hoursByLine(@Param("statuses") Collection<TimesheetStatus> statuses);

    /** Righe di commessa con delle ore, anche solo in bozza. */
    @Query("select distinct e.projectLineId from Timesheet t join t.entries e where e.projectLineId in :lines")
    List<UUID> usedLines(@Param("lines") Collection<UUID> lines);

    /** Ore per riga di commessa e mese, fino al mese indicato. */
    @Query("select e.projectLineId as lineId, t.month as monthOn, sum(e.hours) as hours from Timesheet t"
            + " join t.entries e where t.status = :status and t.month <= :until and e.projectLineId is not null"
            + " group by e.projectLineId, t.month")
    List<MonthHours> hoursByMonth(@Param("status") TimesheetStatus status, @Param("until") LocalDate until);

    /** Ore giorno per giorno di queste righe in un mese. */
    @Query("select e.day as dayOn, e.projectLineId as lineId, e.hours as hours from Timesheet t join t.entries e"
            + " where t.status = :status and t.month = :month and e.projectLineId in :lines"
            + " order by e.day, e.projectLineId")
    List<DayHours> hoursByDay(
            @Param("status") TimesheetStatus status,
            @Param("month") LocalDate month,
            @Param("lines") Collection<UUID> lines);

    /** Ore approvate giorno per giorno in un periodo, anche quelle interne. */
    @Query("select t.employeeId as employeeId, e.day as dayOn, e.projectLineId as lineId, e.hours as hours"
            + " from Timesheet t join t.entries e where t.status = it.orbita.consulting.model.TimesheetStatus.APPROVED"
            + " and e.day between :from and :to")
    List<WorkedDay> approvedDays(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select t.employeeId as employeeId, sum(e.hours) as hours from Timesheet t join t.entries e"
            + " where t.status = :status and e.day between :from and :to group by t.employeeId")
    List<PersonHours> hoursByPerson(
            @Param("status") TimesheetStatus status, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select distinct t from Timesheet t left join fetch t.entries where t.month = :month")
    List<Timesheet> findByMonth(@Param("month") LocalDate month);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Timesheet t where t.id = :id")
    Optional<Timesheet> lockById(@Param("id") UUID id);

    /** Blocca i mesi di queste persone: mentre si fattura nessuno riapre le ore. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Timesheet t where t.employeeId in :people and t.month <= :until order by t.id")
    List<Timesheet> lockUntil(@Param("people") Collection<UUID> people, @Param("until") LocalDate until);

    interface WorkedDay extends PersonHours {
        LocalDate getDayOn();

        /** Nullo per le ore interne. */
        @Nullable
        UUID getLineId();
    }

    interface PersonHours {
        UUID getEmployeeId();

        BigDecimal getHours();
    }

    interface MonthHours extends LineHours {
        LocalDate getMonthOn();
    }

    interface DayHours extends LineHours {
        LocalDate getDayOn();
    }

    interface LineHours {
        UUID getLineId();

        BigDecimal getHours();
    }
}
