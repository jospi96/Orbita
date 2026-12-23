package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.workforce.dao.LeaveAccountRepository;
import it.orbita.workforce.dto.LeaveBalance;
import it.orbita.workforce.dto.LeaveStatement;
import it.orbita.workforce.entity.EmploymentContract;
import it.orbita.workforce.entity.Leave;
import it.orbita.workforce.entity.LeaveAccount;
import it.orbita.workforce.entity.Terms;
import it.orbita.workforce.model.AbsenceStatus;
import it.orbita.workforce.model.LeaveType;
import it.orbita.workforce.service.impl.WorkCalendarServiceImpl.Schedule;

/** Saldi: ogni mese concluso matura un dodicesimo delle ore annue, se il contratto copre il giorno 15. */
@Service
@Transactional(readOnly = true, propagation = Propagation.MANDATORY)
class LeaveBalanceServiceImpl {

    private static final int MID_MONTH = 15;
    private static final BigDecimal MONTHS = new BigDecimal(12);
    private static final BigDecimal HUNDRED = new BigDecimal(100);

    /** Decimali in piu' durante la somma, per non perdere centesimi di ora ogni mese. */
    private static final int PRECISION = 8;

    private final LeaveAccountRepository accounts;

    LeaveBalanceServiceImpl(LeaveAccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Conto della persona; se nessuno l'ha scritto parte da zero a inizio anno, o dal primo contratto. */
    LeaveAccount account(UUID employeeId, Schedule schedule, LocalDate today) {
        return accounts.findByEmployeeId(employeeId).orElseGet(() -> {
            LocalDate yearStart = today.withDayOfYear(1);
            LocalDate start = schedule.contracts().stream()
                    .map(EmploymentContract::getStartsOn)
                    .min(LocalDate::compareTo)
                    .filter(first -> first.isAfter(yearStart))
                    .orElse(yearStart);
            LeaveAccount account = new LeaveAccount(employeeId);
            account.update(start, BigDecimal.ZERO, BigDecimal.ZERO, null, null);
            return account;
        });
    }

    /** Saldo di ferie o permessi; nullo se alla persona non ne spettano. */
    @Nullable
    LeaveBalance balance(
            LeaveType type, LeaveAccount account, Schedule schedule, List<Leave> absences, LocalDate today) {
        boolean vacation = type == LeaveType.VACATION;
        BigDecimal own = vacation ? account.getVacationYear() : account.getPermitYear();
        BigDecimal opening = vacation ? account.getVacationOpening() : account.getPermitOpening();
        if (!entitled(own, opening, schedule)) {
            return null;
        }
        Function<Terms, BigDecimal> yearly = vacation ? Terms::getLeaveHours : Terms::getPermitHours;
        LocalDate from = account.getCountedFrom();
        BigDecimal accrued = opening.add(accrued(schedule, own, yearly, from, today.withDayOfMonth(1)));
        BigDecimal atYearEnd = opening.add(
                accrued(schedule, own, yearly, from, today.withDayOfYear(1).plusYears(1)));
        BigDecimal taken = hours(schedule, absences, type, AbsenceStatus.APPROVED, from);
        BigDecimal pending = hours(schedule, absences, type, AbsenceStatus.PENDING, from);
        return new LeaveBalance(
                round(accrued),
                round(taken),
                round(pending),
                round(accrued.subtract(taken)),
                round(atYearEnd.subtract(taken).subtract(pending)));
    }

    /** Situazione a fine mese; nulla se non spettano, o se il conto della persona parte dopo. */
    @Nullable
    LeaveStatement statement(
            LeaveType type, LeaveAccount account, Schedule schedule, List<Leave> absences, LocalDate monthEnd) {
        boolean vacation = type == LeaveType.VACATION;
        BigDecimal own = vacation ? account.getVacationYear() : account.getPermitYear();
        BigDecimal opening = vacation ? account.getVacationOpening() : account.getPermitOpening();
        LocalDate from = account.getCountedFrom();
        if (from.isAfter(monthEnd) || !entitled(own, opening, schedule)) {
            return null;
        }
        Function<Terms, BigDecimal> yearly = vacation ? Terms::getLeaveHours : Terms::getPermitHours;
        LocalDate yearStart = monthEnd.withDayOfYear(1);
        LocalDate start = from.isAfter(yearStart) ? from : yearStart;
        BigDecimal previous = round(opening.add(accrued(schedule, own, yearly, from, yearStart))
                .subtract(taken(schedule, absences, type, from, yearStart.minusDays(1))));
        BigDecimal accrued = round(accrued(schedule, own, yearly, start, monthEnd.plusDays(1)));
        BigDecimal taken = round(taken(schedule, absences, type, start, monthEnd));
        return new LeaveStatement(
                previous, accrued, taken, previous.add(accrued).subtract(taken));
    }

    private static boolean entitled(@Nullable BigDecimal own, BigDecimal opening, Schedule schedule) {
        return own != null
                || opening.signum() != 0
                || schedule.contracts().stream()
                        .anyMatch(contract -> schedule.agreementOf(contract).isPresent());
    }

    private static BigDecimal taken(
            Schedule schedule, List<Leave> absences, LeaveType type, LocalDate from, LocalDate to) {
        return absences.stream()
                .filter(absence -> absence.getType() == type && absence.getStatus() == AbsenceStatus.APPROVED)
                .map(absence -> schedule.absenceBetween(absence, from, to))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal accrued(
            Schedule schedule,
            @Nullable BigDecimal own,
            Function<Terms, BigDecimal> yearly,
            LocalDate from,
            LocalDate until) {
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate month = from; month.isBefore(until); month = month.plusMonths(1)) {
            Optional<EmploymentContract> contract = schedule.contractOn(month.withDayOfMonth(MID_MONTH));
            if (contract.isEmpty()) {
                continue;
            }
            BigDecimal annual = own != null
                    ? own
                    : schedule.agreementOf(contract.get())
                            .map(agreement -> yearly.apply(agreement.getTerms())
                                    .multiply(contract.get().getPartTimePercent())
                                    .divide(HUNDRED, PRECISION, RoundingMode.HALF_UP))
                            .orElse(BigDecimal.ZERO);
            total = total.add(annual.divide(MONTHS, PRECISION, RoundingMode.HALF_UP));
        }
        return total;
    }

    private static BigDecimal hours(
            Schedule schedule, List<Leave> absences, LeaveType type, AbsenceStatus status, LocalDate from) {
        return absences.stream()
                .filter(absence -> absence.getType() == type && absence.getStatus() == status)
                .map(absence -> schedule.absenceSince(absence, from))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal round(BigDecimal hours) {
        return hours.setScale(2, RoundingMode.HALF_UP);
    }
}
