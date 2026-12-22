package it.orbita.workforce.dao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.Leave;

public interface LeaveRepository extends JpaRepository<Leave, UUID> {

    List<Leave> findByEmployeeIdOrderByStartsOnDesc(UUID employeeId);

    List<Leave> findByEmployeeIdInAndEndsOnGreaterThanEqualOrderByStartsOn(Collection<UUID> employeeIds, LocalDate day);
}
