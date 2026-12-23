package it.orbita.workforce.service.impl;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.workforce.dao.EmploymentContractRepository;
import it.orbita.workforce.dao.LaborAgreementRepository;
import it.orbita.workforce.dto.AgreementMinimumDto;
import it.orbita.workforce.dto.AgreementRequest;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.dto.AgreementTemplate;
import it.orbita.workforce.dto.SeniorityAmountDto;
import it.orbita.workforce.dto.SeniorityRuleDto;
import it.orbita.workforce.entity.AgreementMinimum;
import it.orbita.workforce.entity.EmploymentContract;
import it.orbita.workforce.entity.LaborAgreement;
import it.orbita.workforce.entity.Terms;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.service.AgreementService;

/** I modelli stanno in {@code workforce/agreement-templates.json}: l'azienda ne tiene una copia modificabile. */
@Service
@Transactional(readOnly = true)
class AgreementServiceImpl implements AgreementService {

    private static final String TEMPLATES = "workforce/agreement-templates.json";
    private static final String ACTIVITY = "LABOR_AGREEMENT_CHANGED";

    private final LaborAgreementRepository agreements;
    private final EmploymentContractRepository contracts;
    private final ActivityLog activities;
    private final List<AgreementTemplate> templates;

    AgreementServiceImpl(
            LaborAgreementRepository agreements,
            EmploymentContractRepository contracts,
            ActivityLog activities,
            JsonMapper json) {
        this.agreements = agreements;
        this.contracts = contracts;
        this.activities = activities;
        this.templates = readTemplates(json);
    }

    @Override
    public List<AgreementResponse> list() {
        return agreements.findAllByOrderByNameAsc().stream()
                .map(AgreementServiceImpl::toResponse)
                .toList();
    }

    @Override
    public List<AgreementTemplate> templates() {
        return templates;
    }

    @Override
    @Transactional
    public AgreementResponse create(AgreementRequest request) {
        requireUniqueName(request.name(), null);
        LaborAgreement agreement = new LaborAgreement(request.name());
        apply(agreement, request);
        activities.record(ACTIVITY, "Contratto nazionale " + agreement.getName() + " aggiunto");
        return toResponse(agreements.save(agreement));
    }

    @Override
    @Transactional
    public AgreementResponse update(UUID id, AgreementRequest request) {
        LaborAgreement agreement = find(id);
        requireUniqueName(request.name(), id);
        apply(agreement, request);
        contracts.findByAgreementId(id).stream()
                .map(EmploymentContract::getLevel)
                .filter(level -> level != null && !agreement.hasLevel(level))
                .findFirst()
                .ifPresent(level -> {
                    throw new BusinessRuleException(
                            WorkforceErrorCode.AGREEMENT_IN_USE, "Il livello " + level + " e' usato da un contratto");
                });
        activities.record(ACTIVITY, "Contratto nazionale " + agreement.getName() + " modificato");
        return toResponse(agreement);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        LaborAgreement agreement = find(id);
        if (!contracts.findByAgreementId(id).isEmpty()) {
            throw new BusinessRuleException(
                    WorkforceErrorCode.AGREEMENT_IN_USE, "Il contratto nazionale e' usato da almeno una persona");
        }
        agreements.delete(agreement);
        activities.record(ACTIVITY, "Contratto nazionale " + agreement.getName() + " eliminato");
    }

    private static void apply(LaborAgreement agreement, AgreementRequest r) {
        Set<String> seen = new HashSet<>();
        for (AgreementMinimumDto minimum : r.minimums()) {
            if (!seen.add(minimum.level().strip() + "|" + minimum.validFrom())) {
                throw new BusinessRuleException(
                        WorkforceErrorCode.INVALID_AGREEMENT,
                        "Il livello " + minimum.level().strip() + " ha due minimi dalla stessa data");
            }
        }
        agreement.update(
                r.name(),
                new Terms(r.monthsPerYear(), r.hourlyDivisor(), r.weeklyHours(), r.leaveHours(), r.permitHours()),
                r.expiresOn(),
                r.notes(),
                r.minimums().stream()
                        .map(m -> new AgreementMinimum(m.level(), m.validFrom(), m.amount()))
                        .toList());
        applySeniority(agreement, r.seniority());
    }

    private static void applySeniority(LaborAgreement agreement, @Nullable SeniorityRuleDto rule) {
        if (rule == null) {
            agreement.seniority(null, null, Map.of());
            return;
        }
        Map<String, BigDecimal> amounts = new HashMap<>();
        for (SeniorityAmountDto step : rule.amounts()) {
            String level = step.level().strip();
            if (!agreement.hasLevel(level)) {
                throw new BusinessRuleException(
                        WorkforceErrorCode.INVALID_AGREEMENT, "Lo scatto del livello " + level + " non ha un minimo");
            }
            if (amounts.put(level, step.amount()) != null) {
                throw new BusinessRuleException(
                        WorkforceErrorCode.INVALID_AGREEMENT, "Il livello " + level + " ha due importi per lo scatto");
            }
        }
        agreement.seniority(rule.everyMonths(), rule.maxSteps(), amounts);
    }

    private LaborAgreement find(UUID id) {
        return agreements.findById(id).orElseThrow(() -> new ResourceNotFoundException("Contratto nazionale", id));
    }

    private void requireUniqueName(String name, @Nullable UUID currentId) {
        agreements
                .findByNameIgnoreCase(name.strip())
                .filter(other -> !other.getId().equals(currentId))
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            WorkforceErrorCode.DUPLICATE_AGREEMENT, "Esiste gia' un contratto con questo nome");
                });
    }

    private static List<AgreementTemplate> readTemplates(JsonMapper json) {
        try (InputStream file = new ClassPathResource(TEMPLATES).getInputStream()) {
            return List.of(json.readValue(file, AgreementTemplate[].class));
        } catch (IOException e) {
            throw new UncheckedIOException("Modelli dei contratti nazionali non leggibili", e);
        }
    }

    private static AgreementResponse toResponse(LaborAgreement a) {
        Terms terms = a.getTerms();
        return new AgreementResponse(
                a.getId(),
                a.getName(),
                terms.getMonthsPerYear(),
                terms.getHourlyDivisor(),
                terms.getWeeklyHours(),
                terms.getLeaveHours(),
                terms.getPermitHours(),
                a.getExpiresOn(),
                a.getNotes(),
                a.getMinimums().stream()
                        .map(m -> new AgreementMinimumDto(m.getLevel(), m.getValidFrom(), m.getAmount()))
                        .toList(),
                seniority(a));
    }

    private static @Nullable SeniorityRuleDto seniority(LaborAgreement a) {
        if (a.getSeniorityMonths() == null || a.getSeniorityMaxSteps() == null) {
            return null;
        }
        Map<String, BigDecimal> amounts = a.getStepAmounts();
        return new SeniorityRuleDto(
                a.getSeniorityMonths(),
                a.getSeniorityMaxSteps(),
                a.getMinimums().stream()
                        .map(AgreementMinimum::getLevel)
                        .distinct()
                        .filter(amounts::containsKey)
                        .map(level -> new SeniorityAmountDto(level, amounts.get(level)))
                        .toList());
    }
}
