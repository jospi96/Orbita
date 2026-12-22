package it.orbita.payroll.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.PayItem;

public interface PayItemRepository extends JpaRepository<PayItem, UUID> {

    Optional<PayItem> findByName(String name);

    List<PayItem> findAllByOrderByNameAsc();
}
