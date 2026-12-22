package it.orbita.workforce.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.dto.LoanStock;
import it.orbita.inventory.dto.SerialResponse;
import it.orbita.workforce.dto.AssignedEquipmentResponse;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.EquipmentOverview;
import it.orbita.workforce.dto.GiveBackRequest;
import it.orbita.workforce.dto.HandoverRequest;
import it.orbita.workforce.dto.MyEquipment;

/** Dotazioni in uso alle persone: consegna, conferma di ricezione e restituzione. */
public interface EquipmentService {

    MyEquipment mine();

    /** La persona conferma di avere ricevuto la dotazione. */
    AssignedEquipmentResponse confirm(UUID id);

    EquipmentOverview overview();

    AssignedEquipmentResponse handOver(HandoverRequest request);

    AssignedEquipmentResponse giveBack(UUID id, GiveBackRequest request);

    /** Persone attive a cui consegnare. */
    List<EmployeeSummary> people();

    /** Articoli fisici del catalogo che contengono il testo. */
    List<LoanStock> searchItems(@Nullable String query);

    List<SerialResponse> freeSerials(UUID variantId);
}
