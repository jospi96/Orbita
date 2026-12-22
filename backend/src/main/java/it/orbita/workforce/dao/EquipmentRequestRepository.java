package it.orbita.workforce.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.EquipmentRequest;
import it.orbita.workforce.model.EquipmentRequestStatus;

public interface EquipmentRequestRepository extends JpaRepository<EquipmentRequest, UUID> {

    List<EquipmentRequest> findByEmployeeIdOrderByCreatedAtDesc(UUID employeeId);

    List<EquipmentRequest> findByStatusInOrderByCreatedAtAsc(Collection<EquipmentRequestStatus> statuses);

    /** Richieste approvate che aspettano un pezzo di questo articolo, dalla piu' vecchia. */
    List<EquipmentRequest> findByVariantIdAndStatusAndHoldIdIsNullOrderByCreatedAtAsc(
            UUID variantId, EquipmentRequestStatus status);

    int countByLicenseIdAndStatus(UUID licenseId, EquipmentRequestStatus status);
}
