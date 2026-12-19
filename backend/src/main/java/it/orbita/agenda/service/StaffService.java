package it.orbita.agenda.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.dto.WorkShiftResponse;

/** Staff del tenant corrente: operatori, competenze e turni (RF-05). */
public interface StaffService {

    List<OperatorResponse> listOperators();

    OperatorResponse get(UUID operatorId);

    OperatorResponse createOperator(CreateOperatorRequest request);

    /** "Seleziona tutte": assegna tutte le competenze attive, o solo quelle di una categoria. */
    OperatorResponse assignAllSkills(UUID operatorId, UUID categoryId);

    OperatorResponse replaceSkills(UUID operatorId, Set<UUID> skillIds);

    WorkShiftResponse addWeeklyShift(UUID operatorId, WorkShiftRequest request);

    List<WorkShiftResponse> listShifts(UUID operatorId);
}
