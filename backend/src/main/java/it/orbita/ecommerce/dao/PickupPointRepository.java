package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.PickupPoint;

public interface PickupPointRepository extends JpaRepository<PickupPoint, UUID> {

    List<PickupPoint> findAllByOrderByPositionAscNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
}
