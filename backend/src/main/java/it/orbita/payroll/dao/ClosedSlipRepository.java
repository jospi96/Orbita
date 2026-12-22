package it.orbita.payroll.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.ClosedSlip;

public interface ClosedSlipRepository extends JpaRepository<ClosedSlip, UUID> {

    List<ClosedSlip> findByMonthOrderByPosition(LocalDate month);

    List<ClosedSlip> findByEmployeeIdOrderByMonthDescPosition(UUID employeeId);

    void deleteByMonth(LocalDate month);
}
