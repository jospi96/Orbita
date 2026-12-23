package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.PayEntryRepository;
import it.orbita.payroll.dao.PayItemRepository;
import it.orbita.payroll.dao.PayrollMonthRepository;
import it.orbita.payroll.dao.WorkRegisterRepository;
import it.orbita.payroll.dto.PayrollMonthResponse;
import it.orbita.payroll.dto.PayrollSettingsDto;
import it.orbita.payroll.dto.SlipDifference;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.entity.PayEntry;
import it.orbita.payroll.entity.PayItem;
import it.orbita.payroll.entity.PayrollMonth;
import it.orbita.payroll.entity.WorkRegister;
import it.orbita.payroll.exception.PayrollErrorCode;
import it.orbita.payroll.model.MonthState;
import it.orbita.payroll.service.PayrollMonthService;
import it.orbita.payroll.util.DefaultItems;
import it.orbita.payroll.util.PayrollTotals;
import it.orbita.payroll.util.RegisterPdf;
import it.orbita.payroll.util.SlipSnapshot;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.table.TableWriter;
import it.orbita.workforce.service.TeamService;

@Service
@Transactional(readOnly = true)
class PayrollMonthServiceImpl implements PayrollMonthService {

    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final int DECEMBER = 12;

    private final SlipEngineServiceImpl engine;
    private final ClosedSlipServiceImpl closed;
    private final PayrollSettingsServiceImpl settings;
    private final PayrollMonthRepository months;
    private final WorkRegisterRepository registers;
    private final PayEntryRepository entries;
    private final PayItemRepository items;
    private final YearTurnServiceImpl yearTurn;
    private final TeamService team;
    private final ActivityLog activities;
    private final Clock clock;

    PayrollMonthServiceImpl(
            SlipEngineServiceImpl engine,
            ClosedSlipServiceImpl closed,
            PayrollSettingsServiceImpl settings,
            PayrollMonthRepository months,
            WorkRegisterRepository registers,
            PayEntryRepository entries,
            PayItemRepository items,
            YearTurnServiceImpl yearTurn,
            TeamService team,
            ActivityLog activities,
            Clock clock) {
        this.engine = engine;
        this.closed = closed;
        this.settings = settings;
        this.months = months;
        this.registers = registers;
        this.entries = entries;
        this.items = items;
        this.yearTurn = yearTurn;
        this.team = team;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public PayrollMonthResponse state(LocalDate day) {
        LocalDate month = day.withDayOfMonth(1);
        Optional<PayrollMonth> last = months.findFirstByOrderByMonthDesc();
        return months.findByMonth(month)
                .map(found -> new PayrollMonthResponse(
                        month,
                        found.isPublished() ? MonthState.PUBLISHED : MonthState.CLOSED,
                        found.isOfficial(),
                        null,
                        !found.isPublished()
                                && last.filter(other -> other.getMonth().equals(month))
                                        .isPresent(),
                        found.getClosedAt(),
                        found.getClosedBy(),
                        found.getPublishedAt()))
                .orElseGet(() -> new PayrollMonthResponse(
                        month,
                        MonthState.OPEN,
                        settings.current().officialIn(month),
                        blocked(month, last.map(PayrollMonth::getMonth).orElse(null)),
                        false,
                        null,
                        null,
                        null));
    }

    /** I mesi si chiudono in ordine: ognuno dipende da quelli prima. */
    private @Nullable String blocked(LocalDate month, @Nullable LocalDate last) {
        if (month.isAfter(LocalDate.now(clock.withZone(ZoneId.of("Europe/Rome"))))) {
            return "Il mese non è ancora iniziato";
        }
        if (last != null && !last.plusMonths(1).equals(month)) {
            return month.isBefore(last)
                    ? "C'è già un mese chiuso dopo questo"
                    : "Prima va chiuso " + LABEL.format(last.plusMonths(1));
        }
        return null;
    }

    @Override
    @Transactional
    public PayrollMonthResponse close(LocalDate day) {
        LocalDate month = day.withDayOfMonth(1);
        PayrollMonthResponse state = state(month);
        if (state.state() != MonthState.OPEN) {
            throw refused("Il mese è già chiuso");
        }
        if (state.blocked() != null) {
            throw refused(state.blocked());
        }
        List<SlipSnapshot> snapshots = engine.complete(month, person -> true);
        if (snapshots.isEmpty()) {
            throw refused("In questo mese non ci sono cedolini");
        }
        int first = state.official() ? months.lastSheet() + 1 : 0;
        RegisterPdf.Printed printed = RegisterPdf.write(settings.company(), month, snapshots, first);
        PayrollMonth target = new PayrollMonth(
                month,
                state.official(),
                clock.instant(),
                CurrentUser.displayName().orElse(null));
        target.number(first, printed.pages());
        months.saveAndFlush(target);
        closed.save(month, snapshots);
        registers.save(new WorkRegister(month, printed.pdf()));
        if (month.getMonthValue() == DECEMBER) {
            yearTurn.open(month.getYear() + 1, snapshots);
        }
        activities.record("PAYROLL_MONTH_CLOSED", "Cedolini di " + LABEL.format(month) + " chiusi");
        return state(month);
    }

    @Override
    @Transactional
    public PayrollMonthResponse reopen(LocalDate day) {
        PayrollMonth found = requireClosed(day);
        if (!state(found.getMonth()).reopenable()) {
            throw refused("Si riapre solo l'ultimo mese chiuso, prima di pubblicarlo: usa le correzioni");
        }
        closed.delete(found.getMonth());
        registers.deleteByMonth(found.getMonth());
        months.delete(found);
        months.flush();
        activities.record("PAYROLL_MONTH_REOPENED", "Cedolini di " + LABEL.format(found.getMonth()) + " riaperti");
        return state(found.getMonth());
    }

    @Override
    @Transactional
    public PayrollMonthResponse publish(LocalDate day) {
        PayrollMonth found = requireClosed(day);
        if (!found.isPublished()) {
            found.publish(clock.instant());
            months.saveAndFlush(found);
            String month = LABEL.format(found.getMonth());
            closed.of(found.getMonth()).orElseThrow().stream()
                    .map(snapshot -> snapshot.slip().employeeId())
                    .distinct()
                    .forEach(person -> team.notify(
                            person,
                            "Il tuo cedolino di " + month,
                            "Il cedolino di " + month + " è pronto: lo trovi nella tua area personale."));
            activities.record("PAYROLL_MONTH_PUBLISHED", "Cedolini di " + month + " pubblicati ai dipendenti");
        }
        return state(found.getMonth());
    }

    @Override
    public List<SlipDifference> differences(LocalDate day) {
        LocalDate month = requireClosed(day).getMonth();
        Map<UUID, BigDecimal> before = gross(closed.of(month).orElseThrow());
        List<SlipSnapshot> recomputed = engine.compute(month);
        Map<UUID, BigDecimal> now = gross(recomputed);
        Map<UUID, BigDecimal> corrected = entries.findByCorrectedMonth(month).stream()
                .collect(Collectors.toMap(
                        PayEntry::getEmployeeId, entry -> Objects.requireNonNull(entry.getAmount()), BigDecimal::add));
        Map<UUID, String> names = new LinkedHashMap<>();
        Stream.concat(recomputed.stream(), closed.of(month).orElseThrow().stream())
                .forEach(snapshot -> names.putIfAbsent(
                        snapshot.slip().employeeId(), snapshot.slip().employeeName()));
        return names.entrySet().stream()
                .map(person -> {
                    BigDecimal old = before.getOrDefault(person.getKey(), BigDecimal.ZERO);
                    BigDecimal fresh = now.getOrDefault(person.getKey(), BigDecimal.ZERO);
                    BigDecimal done = corrected.getOrDefault(person.getKey(), BigDecimal.ZERO);
                    return new SlipDifference(
                            person.getKey(),
                            person.getValue(),
                            old,
                            fresh,
                            done,
                            fresh.subtract(old).subtract(done));
                })
                .filter(difference -> difference.difference().signum() != 0)
                .toList();
    }

    private static Map<UUID, BigDecimal> gross(List<SlipSnapshot> slips) {
        return slips.stream()
                .map(SlipSnapshot::slip)
                .collect(Collectors.toMap(
                        SlipResponse::employeeId, slip -> slip.totals().gross(), BigDecimal::add));
    }

    @Override
    @Transactional
    public List<SlipDifference> correct(LocalDate day) {
        List<SlipDifference> found = differences(day);
        LocalDate month = day.withDayOfMonth(1);
        LocalDate next =
                months.findFirstByOrderByMonthDesc().orElseThrow().getMonth().plusMonths(1);
        if (found.isEmpty()) {
            return found;
        }
        Set<UUID> paid = engine.compute(next).stream()
                .map(snapshot -> snapshot.slip().employeeId())
                .collect(Collectors.toSet());
        PayItem item = items.findByName(DefaultItems.CORRECTION).orElseGet(() -> items.save(DefaultItems.correction()));
        found.stream()
                .filter(difference -> paid.contains(difference.employeeId()))
                .forEach(difference -> {
                    PayEntry entry = new PayEntry(difference.employeeId(), next);
                    entry.update(item, LABEL.format(month), null, difference.difference());
                    entry.correct(month);
                    entries.save(entry);
                });
        entries.flush();
        activities.record(
                "PAYROLL_MONTH_CORRECTED",
                "Differenze di " + LABEL.format(month) + " aggiunte a " + LABEL.format(next));
        // Resta chi non ha piu' un cedolino a cui aggiungerle.
        return differences(month);
    }

    @Override
    public DataTable totals(LocalDate day) {
        LocalDate month = day.withDayOfMonth(1);
        return PayrollTotals.table(
                month, engine.snapshots(month).stream().map(SlipSnapshot::slip).toList(), state(month));
    }

    @Override
    public TableFile export(LocalDate month, TableFormat format) {
        return new TableFile(
                "totali-cedolini-" + FILE.format(month) + "." + format.extension(),
                format.mediaType(),
                TableWriter.write(totals(month), format));
    }

    @Override
    public TableFile register(LocalDate day) {
        PayrollMonth found = requireClosed(day);
        return new TableFile(
                "libro-unico-" + FILE.format(found.getMonth()) + ".pdf",
                "application/pdf",
                registers.findByMonth(found.getMonth()).orElseThrow().getContent());
    }

    @Override
    public PayrollSettingsDto settings() {
        return settings.read();
    }

    @Override
    @Transactional
    public PayrollSettingsDto updateSettings(PayrollSettingsDto request) {
        return settings.update(request);
    }

    private PayrollMonth requireClosed(LocalDate day) {
        return months.findByMonth(day.withDayOfMonth(1)).orElseThrow(() -> refused("Il mese non è ancora chiuso"));
    }

    private static BusinessRuleException refused(String message) {
        return new BusinessRuleException(PayrollErrorCode.MONTH_STATE, message);
    }
}
