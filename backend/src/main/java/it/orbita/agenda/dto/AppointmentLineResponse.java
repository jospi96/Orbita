package it.orbita.agenda.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record AppointmentLineResponse(UUID serviceId, String serviceName, int durationMinutes, BigDecimal price) {}
