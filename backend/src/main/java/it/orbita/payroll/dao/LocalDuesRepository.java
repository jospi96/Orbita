package it.orbita.payroll.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.LocalDues;

public interface LocalDuesRepository extends JpaRepository<LocalDues, UUID> {

    List<LocalDues> findByYear(int year);

    Optional<LocalDues> findByEmployeeIdAndYear(UUID employeeId, int year);
}
