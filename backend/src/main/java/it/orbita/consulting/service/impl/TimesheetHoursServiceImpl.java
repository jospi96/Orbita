package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.entity.TimeEntry;
import it.orbita.consulting.entity.Timesheet;
import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.workforce.dto.WorkedMonth;
import it.orbita.workforce.service.WorkedHoursSource;

/** Da' a Gestione personale le ore scritte dai consulenti. */
@Service
@Transactional(readOnly = true)
class TimesheetHoursServiceImpl implements WorkedHoursSource {

    private final TimesheetRepository timesheets;

    TimesheetHoursServiceImpl(TimesheetRepository timesheets) {
        this.timesheets = timesheets;
    }

    @Override
    public Map<UUID, WorkedMonth> workedHours(LocalDate month) {
        return timesheets.findByMonth(month.withDayOfMonth(1)).stream()
                .collect(Collectors.toMap(
                        Timesheet::getEmployeeId,
                        sheet -> new WorkedMonth(
                                sheet.getStatus() == TimesheetStatus.APPROVED,
                                sheet.getEntries().stream()
                                        .collect(Collectors.toMap(
                                                TimeEntry::getDay, TimeEntry::getHours, BigDecimal::add)))));
    }
}
