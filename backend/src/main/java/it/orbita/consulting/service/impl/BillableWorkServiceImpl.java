package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.consulting.dao.ClientInvoiceRepository;
import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.model.ProjectStatus;
import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.consulting.model.WorkUnit;

/** Lavoro delle commesse non ancora fatturato: ore approvate, canoni dei mesi passati e consegne. */
@Service
class BillableWorkServiceImpl {

    private final TimesheetRepository timesheets;
    private final ClientInvoiceRepository invoices;

    BillableWorkServiceImpl(TimesheetRepository timesheets, ClientInvoiceRepository invoices) {
        this.timesheets = timesheets;
        this.invoices = invoices;
    }

    /**
     * Lavoro da fatturare.
     *
     * @param month mese del lavoro; nullo se a corpo
     * @param hours ore approvate; nulle per canoni e importi a corpo
     * @param due falso se non e' chiaro che sia ora di fatturarlo
     */
    record Work(
            Project project,
            ProjectLine line,
            @Nullable LocalDate month,
            BigDecimal quantity,
            @Nullable BigDecimal hours,
            boolean due) {

        String key() {
            return month == null ? line.getId().toString() : line.getId() + "_" + month;
        }

        BigDecimal amount() {
            return line.getRate().multiply(quantity);
        }
    }

    /** Riga di commessa in un mese; il mese e' nullo per gli importi a corpo. */
    private record Slot(UUID lineId, @Nullable LocalDate month) {}

    /** Lavoro di queste commesse fino al mese indicato, compreso. */
    List<Work> upTo(LocalDate month, List<Project> projects, BigDecimal hoursPerDay) {
        Set<Slot> invoiced = invoices.invoiced().stream()
                .map(work -> new Slot(work.getLineId(), work.getMonthOn()))
                .collect(Collectors.toCollection(HashSet::new));
        Map<UUID, List<TimesheetRepository.MonthHours>> hours =
                timesheets.hoursByMonth(TimesheetStatus.APPROVED, month).stream()
                        .collect(Collectors.groupingBy(TimesheetRepository.MonthHours::getLineId));
        List<Work> works = new ArrayList<>();
        for (Project project : projects) {
            for (ProjectLine line : project.getLines()) {
                works.addAll(
                        switch (line.getUnit()) {
                            case HOUR, DAY ->
                                timed(project, line, hours.getOrDefault(line.getId(), List.of()), hoursPerDay);
                            case MONTH -> fees(project, line, month, invoiced);
                            case FIXED -> delivery(project, line, month);
                        });
            }
        }
        works.removeIf(work -> invoiced.contains(new Slot(work.line().getId(), work.month())));
        return works;
    }

    /** Ore mandate ma non approvate, per riga di commessa. */
    Map<UUID, BigDecimal> waitingHours(LocalDate month) {
        Map<UUID, BigDecimal> waiting = new HashMap<>();
        timesheets
                .hoursByMonth(TimesheetStatus.SUBMITTED, month)
                .forEach(row -> waiting.merge(row.getLineId(), row.getHours(), BigDecimal::add));
        return waiting;
    }

    private static List<Work> timed(
            Project project, ProjectLine line, List<TimesheetRepository.MonthHours> months, BigDecimal hoursPerDay) {
        return months.stream()
                .sorted(Comparator.comparing(TimesheetRepository.MonthHours::getMonthOn))
                .map(row -> new Work(
                        project,
                        line,
                        row.getMonthOn(),
                        line.getUnit() == WorkUnit.DAY
                                ? row.getHours().divide(hoursPerDay, 2, RoundingMode.HALF_UP)
                                : row.getHours(),
                        row.getHours(),
                        true))
                .toList();
    }

    /** Un canone per ogni mese del periodo, finche' non finiscono i mesi venduti. */
    private static List<Work> fees(Project project, ProjectLine line, LocalDate until, Set<Slot> invoiced) {
        LocalDate start = line.getStartsOn() == null ? project.getStartsOn() : line.getStartsOn();
        LocalDate end = line.getEndsOn() == null ? project.getEndsOn() : line.getEndsOn();
        LocalDate month = start == null ? until : start.withDayOfMonth(1);
        long done = invoiced.stream()
                .filter(slot -> slot.lineId().equals(line.getId()))
                .count();
        long left = line.getBudget().setScale(0, RoundingMode.CEILING).longValue() - done;
        // Senza un inizio o con la commessa chiusa non si sa quali mesi spettano: li sceglie chi fattura.
        boolean due = start != null && project.getStatus() == ProjectStatus.ACTIVE;
        List<Work> works = new ArrayList<>();
        while (left > 0 && !month.isAfter(until) && (end == null || !month.isAfter(end))) {
            if (!invoiced.contains(new Slot(line.getId(), month))) {
                works.add(new Work(project, line, month, BigDecimal.ONE, null, due));
                left--;
            }
            month = month.plusMonths(1);
        }
        return works;
    }

    /** Un importo a corpo si fattura alla consegna, cioe' alla fine della riga. */
    private static List<Work> delivery(Project project, ProjectLine line, LocalDate until) {
        LocalDate delivery = line.getEndsOn();
        LocalDate lastDay = until.plusMonths(1).minusDays(1);
        if (delivery != null && delivery.isAfter(lastDay)) {
            return List.of();
        }
        boolean due = delivery != null && project.getStatus() == ProjectStatus.ACTIVE;
        return List.of(new Work(project, line, null, line.getBudget(), null, due));
    }
}
