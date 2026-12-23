package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.LocalDuesRepository;
import it.orbita.payroll.dao.PayEntryRepository;
import it.orbita.payroll.dao.PayItemRepository;
import it.orbita.payroll.dao.PayProfileRepository;
import it.orbita.payroll.dao.PensionFundRepository;
import it.orbita.payroll.dao.YearOpeningRepository;
import it.orbita.payroll.dto.LocalDuesDto;
import it.orbita.payroll.dto.PayEntryRequest;
import it.orbita.payroll.dto.PayProfileDto;
import it.orbita.payroll.dto.PayrollMonthResponse;
import it.orbita.payroll.dto.PensionChoiceDto;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipSummary;
import it.orbita.payroll.dto.YearOpeningDto;
import it.orbita.payroll.entity.LocalDues;
import it.orbita.payroll.entity.PayEntry;
import it.orbita.payroll.entity.PayItem;
import it.orbita.payroll.entity.PayProfile;
import it.orbita.payroll.entity.PensionChoice;
import it.orbita.payroll.entity.YearOpening;
import it.orbita.payroll.exception.PayrollErrorCode;
import it.orbita.payroll.model.MonthState;
import it.orbita.payroll.model.SlipKind;
import it.orbita.payroll.service.PayrollMonthService;
import it.orbita.payroll.service.PayslipService;
import it.orbita.payroll.util.SlipPdf;
import it.orbita.payroll.util.SlipSnapshot;
import it.orbita.payroll.util.YearPosition;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.table.TableFile;

@Service
@Transactional(readOnly = true)
class PayslipServiceImpl implements PayslipService {

    private final SlipEngineServiceImpl engine;
    private final PayEntryRepository entries;
    private final PayItemRepository items;
    private final PayProfileRepository profiles;
    private final LocalDuesRepository dues;
    private final YearOpeningRepository openings;
    private final PayrollSettingsServiceImpl settings;
    private final PayrollMonthService months;
    private final ClosedSlipServiceImpl closed;
    private final PensionFundRepository funds;
    private final ActivityLog activities;

    PayslipServiceImpl(
            SlipEngineServiceImpl engine,
            PayEntryRepository entries,
            PayItemRepository items,
            PayProfileRepository profiles,
            LocalDuesRepository dues,
            YearOpeningRepository openings,
            PayrollSettingsServiceImpl settings,
            PayrollMonthService months,
            ClosedSlipServiceImpl closed,
            PensionFundRepository funds,
            ActivityLog activities) {
        this.engine = engine;
        this.entries = entries;
        this.items = items;
        this.profiles = profiles;
        this.dues = dues;
        this.openings = openings;
        this.settings = settings;
        this.months = months;
        this.closed = closed;
        this.funds = funds;
        this.activities = activities;
    }

    @Override
    public List<SlipSummary> month(LocalDate month) {
        return engine.snapshots(month).stream()
                .map(SlipSnapshot::slip)
                .map(slip -> new SlipSummary(
                        slip.employeeId(),
                        slip.employeeName(),
                        slip.kind(),
                        slip.agreementName(),
                        slip.totals(),
                        slip.warnings()))
                .toList();
    }

    @Override
    public SlipResponse slip(LocalDate month, UUID employeeId, SlipKind kind) {
        return engine.complete(month, employeeId::equals).stream()
                .map(SlipSnapshot::slip)
                .filter(slip -> slip.employeeId().equals(employeeId) && slip.kind() == kind)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Cedolino", employeeId));
    }

    @Override
    public TableFile pdf(LocalDate month, UUID employeeId, SlipKind kind) {
        PayrollMonthResponse state = months.state(month);
        return SlipPdf.file(
                settings.company(), slip(month, employeeId, kind), state.official(), state.state() != MonthState.OPEN);
    }

    @Override
    @Transactional
    public SlipResponse addEntry(LocalDate month, UUID employeeId, PayEntryRequest request) {
        closed.requireOpen(month);
        SlipResponse slip = slip(month, employeeId, SlipKind.ORDINARY);
        PayItem item = items.findById(request.itemId())
                .filter(PayItem::isActive)
                .orElseThrow(() -> new BusinessRuleException(
                        PayrollErrorCode.INVALID_ENTRY, "La voce di paga scelta non c'e' piu'"));
        PayEntry entry = new PayEntry(employeeId, month);
        entry.update(item, request.note(), request.quantity(), request.amount());
        entries.saveAndFlush(entry);
        activities.record("PAYROLL_ENTRY_CHANGED", item.getName() + " nel cedolino di " + slip.employeeName());
        return slip(month, employeeId, SlipKind.ORDINARY);
    }

    @Override
    @Transactional
    public SlipResponse deleteEntry(LocalDate month, UUID employeeId, UUID entryId) {
        closed.requireOpen(month);
        PayEntry entry = entries.findById(entryId)
                .filter(found -> found.getEmployeeId().equals(employeeId)
                        && found.getMonth().equals(month.withDayOfMonth(1)))
                .orElseThrow(() -> new ResourceNotFoundException("Voce del cedolino", entryId));
        entries.delete(entry);
        entries.flush();
        SlipResponse slip = slip(month, employeeId, SlipKind.ORDINARY);
        activities.record(
                "PAYROLL_ENTRY_CHANGED", entry.getItem().getName() + " tolta dal cedolino di " + slip.employeeName());
        return slip;
    }

    @Override
    public PayProfileDto profile(UUID employeeId, int year) {
        PayProfile profile = profiles.findByEmployeeId(employeeId).orElseGet(() -> new PayProfile(employeeId));
        LocalDues due = dues.findByEmployeeIdAndYear(employeeId, year).orElseGet(() -> new LocalDues(employeeId, year));
        return new PayProfileDto(
                profile.getRegion(),
                profile.getTown(),
                profile.getOtherIncome(),
                profile.getOtherDeductions(),
                profile.isBonuses(),
                profile.isFixedTerm(),
                new LocalDuesDto(due.getRegion(), due.getTown(), due.getTownAdvance()),
                toDto(openings.findByEmployeeIdAndYear(employeeId, year)
                        .orElseGet(() -> new YearOpening(employeeId, year))),
                toDto(profile.getPension()));
    }

    @Override
    @Transactional
    public PayProfileDto updateProfile(UUID employeeId, int year, PayProfileDto request) {
        String name = engine.requireEmployee(employeeId);
        PayProfile profile = profiles.findByEmployeeId(employeeId).orElseGet(() -> new PayProfile(employeeId));
        profile.update(
                request.region(),
                request.town(),
                request.otherIncome(),
                request.otherDeductions(),
                request.bonuses(),
                request.fixedTerm());
        profile.choosePension(pension(request.pension()));
        profiles.save(profile);
        LocalDues due = dues.findByEmployeeIdAndYear(employeeId, year).orElseGet(() -> new LocalDues(employeeId, year));
        due.update(
                request.dues().region(), request.dues().town(), request.dues().townAdvance());
        dues.save(due);
        YearOpeningDto past = request.opening();
        YearOpening opening =
                openings.findByEmployeeIdAndYear(employeeId, year).orElseGet(() -> new YearOpening(employeeId, year));
        opening.update(
                past.fromMonth(),
                new YearPosition(
                        past.contributionBase(),
                        past.extraContribution(),
                        past.taxable(),
                        past.taxPaid(),
                        past.exemptSum(),
                        past.bonus(),
                        past.severance(),
                        past.days(),
                        past.pension(),
                        BigDecimal.ZERO),
                past.severanceFund());
        openings.save(opening);
        activities.record("PAYROLL_PROFILE_CHANGED", "Dati del cedolino di " + name + " modificati");
        return profile(employeeId, year);
    }

    private static YearOpeningDto toDto(YearOpening opening) {
        YearPosition past = opening.position();
        return new YearOpeningDto(
                opening.getFromMonth(),
                past.contributionBase(),
                past.extraContribution(),
                past.taxable(),
                past.taxPaid(),
                past.exemptSum(),
                past.bonus(),
                past.days(),
                past.severance(),
                opening.getSeveranceFund(),
                past.pension());
    }

    private @Nullable PensionChoice pension(@Nullable PensionChoiceDto choice) {
        if (choice == null) {
            return null;
        }
        if (!funds.existsById(choice.fundId())) {
            throw new ResourceNotFoundException("Fondo pensione", choice.fundId());
        }
        return new PensionChoice(
                choice.fundId(),
                choice.from(),
                choice.until(),
                choice.automatic(),
                new PensionChoice.Percents(
                        choice.employeePercent(), choice.companyPercent(), choice.severancePercent()));
    }

    private static @Nullable PensionChoiceDto toDto(PensionChoice choice) {
        UUID fundId = choice.getFundId();
        LocalDate from = choice.getFrom();
        if (fundId == null || from == null) {
            return null;
        }
        PensionChoice.Percents percents = choice.percents();
        return new PensionChoiceDto(
                fundId,
                from,
                choice.getUntil(),
                choice.isAutomatic(),
                percents.employee(),
                percents.company(),
                percents.severance());
    }
}
