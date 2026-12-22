package it.orbita.workforce.entity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.workforce.util.ItalianHolidays;

/** Giorni in cui l'azienda lavora. */
@Entity
@Table(name = "workforce_calendar")
public class WorkCalendar extends TenantScopedEntity {

    /** Giorni della settimana separati da virgole. */
    @Column(name = "work_days", nullable = false, length = 80)
    private String workDays = "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY";

    @ElementCollection
    @CollectionTable(name = "workforce_calendar_closure", joinColumns = @JoinColumn(name = "calendar_id"))
    @OrderColumn(name = "position")
    private List<Closure> closures = new ArrayList<>();

    public void update(Set<DayOfWeek> days, List<Closure> newClosures) {
        workDays = EnumSet.copyOf(days).stream().map(DayOfWeek::name).collect(Collectors.joining(","));
        closures.clear();
        closures.addAll(newClosures);
    }

    public Set<DayOfWeek> weekDays() {
        return Stream.of(workDays.split(","))
                .map(DayOfWeek::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)));
    }

    /** Nome della festa nazionale o aziendale di quel giorno. */
    public Optional<String> holidayOn(LocalDate day) {
        return ItalianHolidays.on(day)
                .or(() -> closures.stream()
                        .filter(closure -> closure.getDay().equals(day))
                        .map(Closure::getName)
                        .findFirst());
    }

    public boolean isWorkDay(LocalDate day) {
        return weekDays().contains(day.getDayOfWeek()) && holidayOn(day).isEmpty();
    }

    public List<Closure> getClosures() {
        return List.copyOf(closures);
    }
}
