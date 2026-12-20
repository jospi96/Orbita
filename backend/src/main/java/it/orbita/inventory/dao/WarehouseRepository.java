package it.orbita.inventory.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.Warehouse;

public interface WarehouseRepository extends JpaRepository<Warehouse, UUID> {

    List<Warehouse> findAllByOrderByPriorityAscNameAsc();

    Optional<Warehouse> findByNameIgnoreCase(String name);
}
