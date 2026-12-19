package it.crm.agenda.staff;

import java.time.DayOfWeek;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkShiftRepository extends JpaRepository<WorkShift, UUID> {
    List<WorkShift> findByOperatorIdAndLocationIdAndDayOfWeek(UUID operatorId, UUID locationId, DayOfWeek day);
}
