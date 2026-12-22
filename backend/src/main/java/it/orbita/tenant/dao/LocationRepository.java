package it.orbita.tenant.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.tenant.entity.Location;

public interface LocationRepository extends JpaRepository<Location, UUID> {

    List<Location> findByActiveTrueOrderByNameAsc();

    List<Location> findAllByOrderByNameAsc();
}
