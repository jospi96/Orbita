package it.orbita.payroll.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.TaxRules;

public interface TaxRulesRepository extends JpaRepository<TaxRules, UUID> {

    List<TaxRules> findAllByOrderByValidFromDesc();
}
