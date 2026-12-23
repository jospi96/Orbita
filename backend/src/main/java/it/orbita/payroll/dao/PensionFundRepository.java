package it.orbita.payroll.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.PensionFund;

public interface PensionFundRepository extends JpaRepository<PensionFund, UUID> {

    List<PensionFund> findAllByOrderByNameAsc();
}
