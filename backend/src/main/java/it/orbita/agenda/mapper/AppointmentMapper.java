package it.orbita.agenda.mapper;

import org.mapstruct.Mapper;

import it.orbita.agenda.dto.AppointmentLineResponse;
import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.entity.Appointment;
import it.orbita.agenda.entity.AppointmentLine;

/** Conversioni degli appuntamenti. */
@Mapper
public interface AppointmentMapper {

    AppointmentResponse toResponse(Appointment appointment);

    AppointmentLineResponse toResponse(AppointmentLine line);
}
