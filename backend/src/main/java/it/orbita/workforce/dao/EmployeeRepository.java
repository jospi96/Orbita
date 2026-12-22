package it.orbita.workforce.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.Employee;

public interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    List<Employee> findAllByOrderByLastNameAscFirstNameAsc();

    List<Employee> findByTaxCode(String taxCode);

    List<Employee> findByUserId(UUID userId);
}
