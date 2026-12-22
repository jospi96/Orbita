package it.orbita.payroll.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.LocalTax;

public interface LocalTaxRepository extends JpaRepository<LocalTax, UUID> {

    List<LocalTax> findAllByOrderByIncomeYearDescKindAscNameAsc();
}
