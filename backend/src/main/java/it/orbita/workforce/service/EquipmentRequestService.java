package it.orbita.workforce.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.dto.EquipmentDecisionRequest;
import it.orbita.workforce.dto.EquipmentOption;
import it.orbita.workforce.dto.EquipmentRequestResponse;
import it.orbita.workforce.dto.NewEquipmentRequest;

/** Richieste di dotazioni: chi chiede, chi approva, chi le chiude. */
public interface EquipmentRequestService {

    /** Quello che si puo' chiedere scegliendo da un elenco. */
    List<EquipmentOption> options();

    EquipmentRequestResponse request(NewEquipmentRequest request);

    /** Ritira una propria richiesta non ancora consegnata. */
    EquipmentRequestResponse withdraw(UUID id);

    /** Richieste in attesa di risposta di chi si puo' approvare, e quelle sopra il limite per l'amministratore. */
    List<EquipmentRequestResponse> toDecide();

    /**
     * Risponde. Se la spesa supera il limite il si' del responsabile passa la richiesta all'amministratore;
     * quando e' definitivo il pezzo si mette da parte, o si chiede di ordinarlo.
     */
    EquipmentRequestResponse decide(UUID id, EquipmentDecisionRequest decision);

    /** Chi consegna chiude una richiesta approvata che non si puo' soddisfare. */
    EquipmentRequestResponse cancel(UUID id, @Nullable String reason);

    /** E' arrivata merce: mette da parte i pezzi per chi li aspetta, dalla richiesta piu' vecchia. */
    void restocked(UUID tenantId, UUID variantId);
}
