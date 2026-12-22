package it.orbita.payroll.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.LocalDuesRepository;
import it.orbita.payroll.dao.PayEntryRepository;
import it.orbita.payroll.dao.PayItemRepository;
import it.orbita.payroll.dao.PayProfileRepository;
import it.orbita.payroll.dao.YearOpeningRepository;
import it.orbita.payroll.dto.LocalDuesDto;
import it.orbita.payroll.dto.PayEntryRequest;
import it.orbita.payroll.dto.PayProfileDto;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipSummary;
import it.orbita.payroll.dto.YearOpeningDto;
import it.orbita.payroll.entity.LocalDues;
import it.orbita.payroll.entity.PayEntry;
import it.orbita.payroll.entity.PayItem;
import it.orbita.payroll.entity.PayProfile;
import it.orbita.payroll.entity.YearOpening;
import it.orbita.payroll.exception.PayrollErrorCode;
import it.orbita.payroll.model.SlipKind;
import it.orbita.payroll.service.PayslipService;
import it.orbita.payroll.util.SlipPdf;
import it.orbita.payroll.util.YearPosition;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.Slugs;
import it.orbita.tenant.service.TenantService;

@Service
@Transactional(readOnly = true)
class PayslipServiceImpl implements PayslipService {

    private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM");

    private final SlipEngineServiceImpl engine;
    private final PayEntryRepository entries;
    private final PayItemRepository items;
    private final PayProfileRepository profiles;
    private final LocalDuesRepository dues;
    private final YearOpeningRepository openings;
    private final TenantService tenants;
    private final ActivityLog activities;

    PayslipServiceImpl(
            SlipEngineServiceImpl engine,
            PayEntryRepository entries,
            PayItemRepository items,
            PayProfileRepository profiles,
            LocalDuesRepository dues,
            YearOpeningRepository openings,
            TenantService tenants,
            ActivityLog activities) {
        this.engine = engine;
        this.entries = entries;
        this.items = items;
        this.profiles = profiles;
        this.dues = dues;
        this.openings = openings;
        this.tenants = tenants;
        this.activities = activities;
    }

    @Override
    public List<SlipSummary> month(LocalDate month) {
        return engine.month(month).stream()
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
        return engine.month(month).stream()
                .filter(slip -> slip.employeeId().equals(employeeId) && slip.kind() == kind)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Cedolino", employeeId));
    }

    @Override
    public TableFile pdf(LocalDate month, UUID employeeId, SlipKind kind) {
        SlipResponse slip = slip(month, employeeId, kind);
        String company = tenants.get(TenantContext.require()).name();
        String name = (kind == SlipKind.ORDINARY ? "cedolino" : Slugs.of(kind.label())) + "-" + FILE.format(month) + "-"
                + Slugs.of(slip.employeeName()) + ".pdf";
        return new TableFile(name, "application/pdf", SlipPdf.write(company, slip));
    }

    @Override
    @Transactional
    public SlipResponse addEntry(LocalDate month, UUID employeeId, PayEntryRequest request) {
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
                        .orElseGet(() -> new YearOpening(employeeId, year))));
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
                        past.days()),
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
                opening.getSeveranceFund());
    }
}
