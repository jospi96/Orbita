package it.orbita.ecommerce.dao;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.VatRule;

public interface VatRuleRepository extends JpaRepository<VatRule, UUID> {}
