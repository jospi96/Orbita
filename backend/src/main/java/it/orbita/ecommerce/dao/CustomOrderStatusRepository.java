package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.CustomOrderStatus;

public interface CustomOrderStatusRepository extends JpaRepository<CustomOrderStatus, UUID> {

    List<CustomOrderStatus> findAllByOrderByPositionAscNameAsc();
}
