package it.crm.agenda.catalog;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffCategoryRepository extends JpaRepository<StaffCategory, UUID> {
    List<StaffCategory> findAllByOrderBySortOrderAsc();
}
