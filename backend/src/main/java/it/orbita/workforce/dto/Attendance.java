package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.AttendanceOrigin;
import it.orbita.workforce.model.LeaveType;

/** Presenze e assenze di un dipendente in un mese. */
public record Attendance(
        UUID employeeId, String name, @Nullable String taxCode, AttendanceOrigin origin, List<AttendanceDay> days) {

    public BigDecimal total(Function<AttendanceDay, BigDecimal> value) {
        return days.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal absent(LeaveType type) {
        return total(day -> day.absences().getOrDefault(type, BigDecimal.ZERO));
    }
}
