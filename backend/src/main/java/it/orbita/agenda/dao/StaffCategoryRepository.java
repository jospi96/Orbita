package it.orbita.agenda.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.StaffCategory;

public interface StaffCategoryRepository extends JpaRepository<StaffCategory, UUID> {

    List<StaffCategory> findAllByOrderBySortOrderAsc();

    boolean existsByNameIgnoreCase(String name);
}
