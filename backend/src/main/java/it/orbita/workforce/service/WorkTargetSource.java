package it.orbita.workforce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.workforce.dto.WorkTarget;

/** Chi conosce i lavori a cui collegare le spese: per la consulenza, le commesse. */
public interface WorkTargetSource {

    /** Lavori aperti di una persona. */
    List<WorkTarget> targets(UUID employeeId);

    /** Vero se la nota spese e' gia' stata riaddebitata: non si puo' piu' correggere. */
    boolean charged(UUID reportId);
}
