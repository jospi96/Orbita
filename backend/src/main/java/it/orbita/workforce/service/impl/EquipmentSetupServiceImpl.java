package it.orbita.workforce.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dto.LoanStock;
import it.orbita.inventory.service.LoanService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.workforce.dao.AssignedEquipmentRepository;
import it.orbita.workforce.dao.EquipmentRequestRepository;
import it.orbita.workforce.dao.EquipmentSettingsRepository;
import it.orbita.workforce.dao.SoftwareLicenseRepository;
import it.orbita.workforce.dto.EquipmentCatalogRequest;
import it.orbita.workforce.dto.EquipmentSettingsDto;
import it.orbita.workforce.dto.SoftwareLicenseRequest;
import it.orbita.workforce.dto.SoftwareLicenseResponse;
import it.orbita.workforce.entity.EquipmentSettings;
import it.orbita.workforce.entity.SoftwareLicense;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.EquipmentRequestStatus;
import it.orbita.workforce.service.EquipmentSetupService;

@Service
@Transactional(readOnly = true)
class EquipmentSetupServiceImpl implements EquipmentSetupService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final String LICENSE_ACTIVITY = "LICENSE_CHANGED";

    private final EquipmentSettingsRepository settings;
    private final SoftwareLicenseRepository licenses;
    private final EquipmentRequestRepository requests;
    private final AssignedEquipmentRepository equipment;
    private final LoanService loans;
    private final ActivityLog activities;
    private final Clock clock;

    EquipmentSetupServiceImpl(
            EquipmentSettingsRepository settings,
            SoftwareLicenseRepository licenses,
            EquipmentRequestRepository requests,
            AssignedEquipmentRepository equipment,
            LoanService loans,
            ActivityLog activities,
            Clock clock) {
        this.settings = settings;
        this.licenses = licenses;
        this.requests = requests;
        this.equipment = equipment;
        this.loans = loans;
        this.activities = activities;
        this.clock = clock;
    }

    EquipmentSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(EquipmentSettings::new);
    }

    /** Posti di una licenza. */
    record Seats(int bought, int used, int requested) {

        int free() {
            return bought - used - requested;
        }

        /** Vero se si puo' assegnare un posto a una richiesta approvata, che e' gia' fra quelle contate. */
        boolean forRequest() {
            return used < bought;
        }
    }

    Seats seats(SoftwareLicense license) {
        return new Seats(
                license.getSeats(),
                equipment.countByLicenseIdAndReturnedOnIsNull(license.getId()),
                requests.countByLicenseIdAndStatus(license.getId(), EquipmentRequestStatus.APPROVED));
    }

    @Override
    public List<SoftwareLicenseResponse> licenses() {
        return licenses.findAllByOrderByNameAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public SoftwareLicenseResponse createLicense(SoftwareLicenseRequest request) {
        SoftwareLicense license = new SoftwareLicense(request.name());
        license.update(details(request));
        licenses.save(license);
        activities.record(LICENSE_ACTIVITY, "Licenza " + license.getName() + " aggiunta");
        return toResponse(license);
    }

    @Override
    @Transactional
    public SoftwareLicenseResponse updateLicense(UUID id, SoftwareLicenseRequest request) {
        SoftwareLicense license = lock(id);
        int used = seats(license).used();
        if (request.seats() < used) {
            throw new BusinessRuleException(
                    WorkforceErrorCode.LICENSE_FULL,
                    "Ci sono " + used + " posti assegnati: liberane qualcuno prima di ridurli");
        }
        license.update(details(request));
        activities.record(LICENSE_ACTIVITY, "Licenza " + license.getName() + " modificata");
        return toResponse(license);
    }

    @Override
    @Transactional
    public SoftwareLicenseResponse renewLicense(UUID id) {
        SoftwareLicense license = lock(id);
        license.renew();
        activities.record(LICENSE_ACTIVITY, "Licenza " + license.getName() + " rinnovata");
        return toResponse(license);
    }

    SoftwareLicense lock(UUID id) {
        return licenses.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Licenza", id));
    }

    @Override
    public List<LoanStock> catalog() {
        return loans.stock(current().getVariantIds());
    }

    @Override
    @Transactional
    public List<LoanStock> updateCatalog(EquipmentCatalogRequest request) {
        List<LoanStock> found = loans.stock(Set.copyOf(request.variantIds()));
        if (found.size() != Set.copyOf(request.variantIds()).size()
                || found.stream().anyMatch(item -> !item.physical())) {
            throw new BusinessRuleException(
                    WorkforceErrorCode.INVALID_EQUIPMENT, "Scegli articoli fisici presenti a catalogo");
        }
        EquipmentSettings row = current();
        row.replaceItems(request.variantIds());
        settings.save(row);
        activities.record("EQUIPMENT_SETTINGS_CHANGED", "Articoli che si possono chiedere modificati");
        return found;
    }

    @Override
    public EquipmentSettingsDto settings() {
        return toDto(current());
    }

    @Override
    @Transactional
    public EquipmentSettingsDto updateSettings(EquipmentSettingsDto request) {
        EquipmentSettings row = current();
        row.update(request.approvalLimit(), request.renewalNoticeDays());
        activities.record("EQUIPMENT_SETTINGS_CHANGED", "Regole sulle dotazioni modificate");
        return toDto(settings.save(row));
    }

    private static EquipmentSettingsDto toDto(EquipmentSettings row) {
        return new EquipmentSettingsDto(row.getApprovalLimit(), row.getRenewalNoticeDays());
    }

    private static SoftwareLicense.Details details(SoftwareLicenseRequest request) {
        return new SoftwareLicense.Details(
                request.name(),
                request.supplier(),
                request.seats(),
                request.seatCost(),
                request.renewsOn(),
                request.renewalMonths(),
                request.note(),
                request.active());
    }

    private SoftwareLicenseResponse toResponse(SoftwareLicense license) {
        Seats seats = seats(license);
        LocalDate notice =
                LocalDate.now(clock.withZone(ZONE)).plusDays(current().getRenewalNoticeDays());
        LocalDate renewsOn = license.getRenewsOn();
        return new SoftwareLicenseResponse(
                license.getId(),
                license.getName(),
                license.getSupplier(),
                seats.bought(),
                seats.used(),
                seats.requested(),
                seats.free(),
                license.getSeatCost(),
                renewsOn,
                license.getRenewalMonths(),
                license.isActive() && renewsOn != null && !renewsOn.isAfter(notice),
                license.getNote(),
                license.isActive());
    }
}
