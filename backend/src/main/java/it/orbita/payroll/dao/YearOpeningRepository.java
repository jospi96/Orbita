package it.orbita.payroll.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.YearOpening;

public interface YearOpeningRepository extends JpaRepository<YearOpening, UUID> {

    List<YearOpening> findByYear(int year);

    Optional<YearOpening> findByEmployeeIdAndYear(UUID employeeId, int year);
}
