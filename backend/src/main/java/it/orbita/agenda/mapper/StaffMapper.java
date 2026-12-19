package it.orbita.agenda.mapper;

import java.util.List;

import org.mapstruct.Mapper;

import it.orbita.agenda.dto.OperatorOption;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.WorkShiftResponse;
import it.orbita.agenda.entity.Operator;
import it.orbita.agenda.entity.WorkShift;

/** Conversioni dello staff: operatori e turni. */
@Mapper
public interface StaffMapper {

    OperatorResponse toResponse(Operator operator);

    List<OperatorResponse> toOperatorResponses(List<Operator> operators);

    OperatorOption toOption(Operator operator);

    List<OperatorOption> toOptions(List<Operator> operators);

    WorkShiftResponse toResponse(WorkShift shift);

    List<WorkShiftResponse> toShiftResponses(List<WorkShift> shifts);
}
