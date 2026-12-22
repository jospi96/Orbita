package it.orbita.consulting.dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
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

    interface LineHours {
        UUID getLineId();

        BigDecimal getHours();
    }
}
