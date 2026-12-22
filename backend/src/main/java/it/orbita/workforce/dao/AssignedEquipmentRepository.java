package it.orbita.workforce.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.workforce.entity.AssignedEquipment;

public interface AssignedEquipmentRepository extends JpaRepository<AssignedEquipment, UUID> {

    List<AssignedEquipment> findByEmployeeIdAndReturnedOnIsNullOrderByAssignedOnDesc(UUID employeeId);

    /** Dotazioni in uso, e quelle restituite da un giorno in poi. */
    @Query("""
            select e from AssignedEquipment e
            where e.returnedOn is null or e.returnedOn >= :since
            order by e.assignedOn desc, e.createdAt desc
            """)
    List<AssignedEquipment> inUseOrReturnedSince(@Param("since") LocalDate since);

    int countByLicenseIdAndReturnedOnIsNull(UUID licenseId);

    int countByEmployeeIdAndReturnedOnIsNull(UUID employeeId);
}
