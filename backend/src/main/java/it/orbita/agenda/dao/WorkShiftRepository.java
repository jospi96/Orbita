package it.orbita.agenda.dao;

import java.time.DayOfWeek;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.WorkShift;

public interface WorkShiftRepository extends JpaRepository<WorkShift, UUID> {

    List<WorkShift> findByOperatorIdAndLocationIdAndDayOfWeek(UUID operatorId, UUID locationId, DayOfWeek day);

    List<WorkShift> findByOperatorIdOrderByDayOfWeekAscStartsAtAsc(UUID operatorId);
}
