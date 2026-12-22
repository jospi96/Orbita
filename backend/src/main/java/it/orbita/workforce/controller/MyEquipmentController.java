package it.orbita.workforce.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.AssignedEquipmentResponse;
import it.orbita.workforce.dto.EquipmentOption;
import it.orbita.workforce.dto.EquipmentRequestResponse;
import it.orbita.workforce.dto.MyEquipment;
import it.orbita.workforce.dto.NewEquipmentRequest;
import it.orbita.workforce.service.EquipmentRequestService;
import it.orbita.workforce.service.EquipmentService;

/** Area personale: richieste e dotazioni di chi ha fatto l'accesso. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/my-equipment")
@Tag(name = "Personale - Le mie dotazioni")
@PreAuthorize("hasAuthority('EQUIPMENT_OWN')")
class MyEquipmentController {

    private final EquipmentService equipment;
    private final EquipmentRequestService requests;

    MyEquipmentController(EquipmentService equipment, EquipmentRequestService requests) {
        this.equipment = equipment;
        this.requests = requests;
    }

    @GetMapping
    @Operation(summary = "Le proprie richieste e quello che si ha in uso")
    MyEquipment mine() {
        return equipment.mine();
    }

    @GetMapping("/options")
    @Operation(summary = "Articoli e licenze che si possono chiedere")
    List<EquipmentOption> options() {
        return requests.options();
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Chiede una dotazione")
    EquipmentRequestResponse request(@Valid @RequestBody NewEquipmentRequest request) {
        return requests.request(request);
    }

    @PostMapping("/requests/{id}/withdraw")
    @Operation(summary = "Ritira una richiesta non ancora consegnata")
    EquipmentRequestResponse withdraw(@PathVariable UUID id) {
        return requests.withdraw(id);
    }

    @PostMapping("/{id}/confirm")
    @Operation(summary = "Conferma di avere ricevuto una dotazione")
    AssignedEquipmentResponse confirm(@PathVariable UUID id) {
        return equipment.confirm(id);
    }
}
