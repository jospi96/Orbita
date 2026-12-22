package it.orbita.payroll.dao;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.WorkRegister;

public interface WorkRegisterRepository extends JpaRepository<WorkRegister, UUID> {

    Optional<WorkRegister> findByMonth(LocalDate month);

    void deleteByMonth(LocalDate month);
}
