package it.orbita.agenda.dto;

import jakarta.validation.constraints.Size;

public record RejectAppointmentRequest(@Size(max = 500) String reason) {}
