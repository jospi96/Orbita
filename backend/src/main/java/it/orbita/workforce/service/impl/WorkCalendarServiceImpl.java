package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.workforce.dao.EmploymentContractRepository;
import it.orbita.workforce.dao.LaborAgreementRepository;
import it.orbita.workforce.dao.WorkCalendarRepository;
import it.orbita.workforce.entity.EmploymentContract;
import it.orbita.workforce.entity.LaborAgreement;
import it.orbita.workforce.entity.Leave;
import it.orbita.workforce.entity.WorkCalendar;

/** Quante ore lavora una persona in un giorno, secondo calendario aziendale e contratto. */
@Service
@Transactional(readOnly = true, propagation = Propagation.MANDATORY)
class WorkCalendarServiceImpl {

    private static final BigDecimal HUNDRED = new BigDecimal(100);

    /** Esterni e persone senza contratto. */
    private static final BigDecimal DEFAULT_DAY = new BigDecimal("8.00");

    private final WorkCalendarRepository calendars;
    private final EmploymentContractRepository contracts;
    private final LaborAgreementRepository agreements;

    WorkCalendarServiceImpl(
            WorkCalendarRepository calendars,
            EmploymentContractRepository contracts,
            LaborAgreementRepository agreements) {
        this.calendars = calendars;
        this.contracts = contracts;
        this.agreements = agreements;
    }

    WorkCalendar company() {
        return calendars.findFirstByOrderByCreatedAtAsc().orElseGet(WorkCalendar::new);
    }

    Schedule of(UUID employeeId) {
        List<EmploymentContract> all = contracts.findByEmployeeIdOrderByStartsOnDesc(employeeId);
        Map<UUID, LaborAgreement> rules = agreements
                .findAllById(all.stream()
                        .map(EmploymentContract::getAgreementId)
                        .filter(id -> id != null)
                        .distinct()
                        .toList())
                .stream()
                .collect(Collectors.toMap(LaborAgreement::getId, Function.identity()));
        return new Schedule(company(), all, rules);
    }

    /** Orario di una persona, letto una volta per calcolare tanti giorni. */
    record Schedule(WorkCalendar calendar, List<EmploymentContract> contracts, Map<UUID, LaborAgreement> agreements) {

        /** Ore previste: zero nei giorni di festa e di riposo. */
        BigDecimal hoursOn(LocalDate day) {
            return calendar.isWorkDay(day) ? fullDay(day) : BigDecimal.ZERO;
        }

        /** Ore di una giornata intera con il contratto di quel giorno. */
        BigDecimal fullDay(LocalDate day) {
            return contractOn(day)
                    .flatMap(contract -> agreementOf(contract)
                            .map(agreement -> agreement
                                    .getTerms()
                                    .getWeeklyHours()
                                    .multiply(contract.getPartTimePercent())
                                    .divide(
                                            HUNDRED.multiply(BigDecimal.valueOf(
                                                    calendar.weekDays().size())),
                                            2,
                                            RoundingMode.HALF_UP)))
                    .orElse(DEFAULT_DAY);
        }

        /** Ore di lavoro coperte dall'assenza in quel giorno. */
        BigDecimal absenceOn(Leave absence, LocalDate day) {
            if (!absence.covers(day)) {
                return BigDecimal.ZERO;
            }
            BigDecimal expected = hoursOn(day);
            BigDecimal hours = absence.getHours();
            return hours == null ? expected : hours.min(expected);
        }

        /** Ore di lavoro coperte dall'assenza da un certo giorno in poi. */
        BigDecimal absenceSince(Leave absence, @Nullable LocalDate from) {
            return absenceBetween(absence, from, absence.getEndsOn());
        }

        /** Ore di lavoro coperte dall'assenza in un periodo, estremi compresi. */
        BigDecimal absenceBetween(Leave absence, @Nullable LocalDate from, LocalDate to) {
            LocalDate start = from == null || from.isBefore(absence.getStartsOn()) ? absence.getStartsOn() : from;
            LocalDate end = to.isBefore(absence.getEndsOn()) ? to : absence.getEndsOn();
            if (start.isAfter(end)) {
                return BigDecimal.ZERO;
            }
            return start.datesUntil(end.plusDays(1))
                    .map(day -> absenceOn(absence, day))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        Optional<EmploymentContract> contractOn(LocalDate day) {
            return contracts.stream()
                    .filter(contract -> contract.isActiveOn(day))
                    .findFirst();
        }

        /** Contratto nazionale; vuoto per gli esterni. */
        Optional<LaborAgreement> agreementOf(EmploymentContract contract) {
            return Optional.ofNullable(contract.getAgreementId()).map(agreements::get);
        }
    }
}
