package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.AgreementRulesRepository;
import it.orbita.payroll.dao.LocalTaxRepository;
import it.orbita.payroll.dao.PayEntryRepository;
import it.orbita.payroll.dao.PayItemRepository;
import it.orbita.payroll.dao.TaxRulesRepository;
import it.orbita.payroll.dto.AgreementRulesRequest;
import it.orbita.payroll.dto.AgreementRulesResponse;
import it.orbita.payroll.dto.BracketDto;
import it.orbita.payroll.dto.LocalTaxRequest;
import it.orbita.payroll.dto.LocalTaxResponse;
import it.orbita.payroll.dto.PayItemRequest;
import it.orbita.payroll.dto.PayItemResponse;
import it.orbita.payroll.dto.RuleAmount;
import it.orbita.payroll.dto.TaxRulesRequest;
import it.orbita.payroll.dto.TaxRulesResponse;
import it.orbita.payroll.entity.AgreementRules;
import it.orbita.payroll.entity.Bracket;
import it.orbita.payroll.entity.LocalTax;
import it.orbita.payroll.entity.PayItem;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.exception.PayrollErrorCode;
import it.orbita.payroll.model.AgreementRule;
import it.orbita.payroll.model.TaxRule;
import it.orbita.payroll.service.PayrollSetupService;
import it.orbita.payroll.util.DefaultItems;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.service.AgreementService;

@Service
@Transactional(readOnly = true)
class PayrollSetupServiceImpl implements PayrollSetupService {

    private static final String ACTIVITY = "PAYROLL_RULES_CHANGED";
    private static final BigDecimal WHOLE_HOUR = new BigDecimal(100);

    private final TaxRulesRepository taxRules;
    private final AgreementRulesRepository agreementRules;
    private final PayItemRepository items;
    private final PayEntryRepository entries;
    private final LocalTaxRepository localTaxes;
    private final AgreementService agreements;
    private final PayrollRulesServiceImpl rules;
    private final ActivityLog activities;

    PayrollSetupServiceImpl(
            TaxRulesRepository taxRules,
            AgreementRulesRepository agreementRules,
            PayItemRepository items,
            PayEntryRepository entries,
            LocalTaxRepository localTaxes,
            AgreementService agreements,
            PayrollRulesServiceImpl rules,
            ActivityLog activities) {
        this.taxRules = taxRules;
        this.agreementRules = agreementRules;
        this.items = items;
        this.entries = entries;
        this.localTaxes = localTaxes;
        this.agreements = agreements;
        this.rules = rules;
        this.activities = activities;
    }

    @Override
    public List<TaxRulesResponse> taxRules() {
        List<TaxRules> own = taxRules.findAllByOrderByValidFromDesc();
        return (own.isEmpty() ? List.of(PayrollRulesServiceImpl.initial()) : own)
                .stream()
                        .map(found -> toResponse(found, own.isEmpty() ? null : found.getId()))
                        .toList();
    }

    @Override
    @Transactional
    public TaxRulesResponse createTaxRules(TaxRulesRequest request) {
        if (!request.validFrom().equals(PayrollRulesServiceImpl.INITIAL) && taxRules.count() == 0) {
            // La prima decorrenza nuova non deve cambiare i mesi precedenti.
            taxRules.save(PayrollRulesServiceImpl.initial());
        }
        return save(new TaxRules(request.validFrom()), request);
    }

    @Override
    @Transactional
    public TaxRulesResponse updateTaxRules(UUID id, TaxRulesRequest request) {
        return save(findRules(id), request);
    }

    private TaxRulesResponse save(TaxRules target, TaxRulesRequest request) {
        taxRules.findAll().stream()
                .filter(other -> !other.equals(target) && other.getValidFrom().equals(request.validFrom()))
                .findFirst()
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            PayrollErrorCode.DUPLICATE_RULES, "Ci sono gia' regole con questa decorrenza");
                });
        if (request.validFrom().getDayOfMonth() != 1) {
            throw invalid("Le regole partono dal primo giorno di un mese");
        }
        if (value(request, TaxRule.SEVERANCE_DIVISOR).signum() == 0) {
            throw invalid("Il divisore del TFR non puo' essere zero");
        }
        target.update(
                request.validFrom(),
                request.amounts(),
                toBrackets(request.taxBrackets(), true),
                toBrackets(request.exemptBrackets(), false));
        activities.record(ACTIVITY, "Regole dei cedolini dal " + request.validFrom() + " modificate");
        TaxRules saved = taxRules.save(target);
        return toResponse(saved, saved.getId());
    }

    private static BigDecimal value(TaxRulesRequest request, TaxRule rule) {
        return request.amounts().getOrDefault(rule, rule.initial());
    }

    @Override
    @Transactional
    public void deleteTaxRules(UUID id) {
        taxRules.delete(findRules(id));
        activities.record(ACTIVITY, "Regole dei cedolini eliminate");
    }

    @Override
    public List<AgreementRulesResponse> agreementRules() {
        return agreements.list().stream()
                .map(agreement -> toResponse(
                        agreement.id(), agreement.name(), rules.agreementRules(agreement.id(), agreement.name())))
                .toList();
    }

    @Override
    @Transactional
    public AgreementRulesResponse updateAgreementRules(UUID agreementId, AgreementRulesRequest request) {
        AgreementResponse agreement = agreements.list().stream()
                .filter(candidate -> candidate.id().equals(agreementId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Contratto nazionale", agreementId));
        AgreementRules target = rules.agreementRules(agreementId, agreement.name());
        target.update(request.amounts());
        activities.record(ACTIVITY, "Regole dei cedolini di " + agreement.name() + " modificate");
        return toResponse(agreementId, agreement.name(), agreementRules.save(target));
    }

    @Override
    @Transactional
    public List<PayItemResponse> items() {
        if (items.count() == 0) {
            items.saveAll(DefaultItems.all());
        }
        return items.findAllByOrderByNameAsc().stream()
                .map(PayrollSetupServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public PayItemResponse createItem(PayItemRequest request) {
        return save(new PayItem(), request);
    }

    @Override
    @Transactional
    public PayItemResponse updateItem(UUID id, PayItemRequest request) {
        PayItem item = items.findById(id).orElseThrow(() -> new ResourceNotFoundException("Voce di paga", id));
        boolean changesPast = item.getKind() != request.kind() || item.getUnit() != request.unit();
        if (changesPast && entries.existsByItemId(id)) {
            throw new BusinessRuleException(
                    PayrollErrorCode.IN_USE,
                    "La voce e' gia' in un cedolino: creane una nuova invece di cambiarne il tipo");
        }
        return save(item, request);
    }

    private PayItemResponse save(PayItem item, PayItemRequest request) {
        items.findAll().stream()
                .filter(other -> !other.equals(item)
                        && other.getName().equalsIgnoreCase(request.name().strip()))
                .findFirst()
                .ifPresent(other -> {
                    throw duplicate("Esiste gia' una voce con questo nome");
                });
        item.update(new PayItem.Details(
                request.name(),
                request.kind(),
                request.unit(),
                request.hourlyPercent() == null ? WHOLE_HOUR : request.hourlyPercent(),
                request.contributed(),
                request.taxed(),
                request.severance(),
                request.active()));
        activities.record(ACTIVITY, "Voce di paga " + item.getName() + " salvata");
        return toResponse(items.save(item));
    }

    @Override
    public List<LocalTaxResponse> localTaxes() {
        return localTaxes.findAllByOrderByIncomeYearDescKindAscNameAsc().stream()
                .map(PayrollSetupServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public LocalTaxResponse createLocalTax(LocalTaxRequest request) {
        return save(new LocalTax(), request);
    }

    @Override
    @Transactional
    public LocalTaxResponse updateLocalTax(UUID id, LocalTaxRequest request) {
        return save(findLocalTax(id), request);
    }

    private LocalTaxResponse save(LocalTax tax, LocalTaxRequest request) {
        localTaxes.findAll().stream()
                .filter(other -> !other.equals(tax)
                        && other.getKind() == request.kind()
                        && other.getIncomeYear() == request.incomeYear()
                        && other.getName().equalsIgnoreCase(request.name().strip()))
                .findFirst()
                .ifPresent(other -> {
                    throw duplicate("Questa addizionale c'e' gia' per lo stesso anno");
                });
        tax.update(
                request.kind(),
                request.name(),
                request.incomeYear(),
                request.exemptIncome(),
                toBrackets(request.brackets(), true));
        activities.record(ACTIVITY, "Addizionale " + tax.getName() + " salvata");
        return toResponse(localTaxes.save(tax));
    }

    @Override
    @Transactional
    public void deleteLocalTax(UUID id) {
        localTaxes.delete(findLocalTax(id));
        activities.record(ACTIVITY, "Addizionale eliminata");
    }

    private TaxRules findRules(UUID id) {
        return taxRules.findById(id).orElseThrow(() -> new ResourceNotFoundException("Regole", id));
    }

    private LocalTax findLocalTax(UUID id) {
        return localTaxes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Addizionale", id));
    }

    /** I limiti devono crescere; solo l'ultimo scaglione puo' (e per le imposte deve) non averne. */
    private static List<Bracket> toBrackets(List<BracketDto> request, boolean openEnded) {
        BigDecimal last = BigDecimal.ZERO;
        for (int i = 0; i < request.size(); i++) {
            BigDecimal upTo = request.get(i).upTo();
            boolean lastOne = i == request.size() - 1;
            if (upTo == null ? !lastOne : upTo.compareTo(last) <= 0) {
                throw invalid("I limiti degli scaglioni devono crescere, e solo l'ultimo puo' essere senza limite");
            }
            if (upTo != null && lastOne && openEnded) {
                throw invalid("L'ultimo scaglione deve essere senza limite");
            }
            last = upTo == null ? last : upTo;
        }
        return request.stream()
                .map(bracket -> new Bracket(bracket.upTo(), bracket.percent()))
                .toList();
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(PayrollErrorCode.INVALID_RULES, message);
    }

    private static BusinessRuleException duplicate(String message) {
        return new BusinessRuleException(PayrollErrorCode.DUPLICATE_NAME, message);
    }

    private static TaxRulesResponse toResponse(TaxRules rules, @Nullable UUID id) {
        return new TaxRulesResponse(
                id,
                rules.getValidFrom(),
                Arrays.stream(TaxRule.values())
                        .map(rule -> new RuleAmount(rule.name(), rule.label(), rule.unit(), rules.amount(rule)))
                        .toList(),
                toDtos(rules.getTaxBrackets()),
                toDtos(rules.getExemptBrackets()));
    }

    private static AgreementRulesResponse toResponse(UUID agreementId, String name, AgreementRules rules) {
        return new AgreementRulesResponse(
                agreementId,
                name,
                Arrays.stream(AgreementRule.values())
                        .map(rule -> new RuleAmount(rule.name(), rule.label(), rule.unit(), rules.amount(rule)))
                        .toList());
    }

    private static List<BracketDto> toDtos(List<Bracket> brackets) {
        return brackets.stream()
                .map(bracket -> new BracketDto(bracket.getUpTo(), bracket.getPercent()))
                .toList();
    }

    private static PayItemResponse toResponse(PayItem item) {
        return new PayItemResponse(
                item.getId(),
                item.getName(),
                item.getKind(),
                item.getUnit(),
                item.getHourlyPercent(),
                item.isContributed(),
                item.isTaxed(),
                item.isSeverance(),
                item.isActive());
    }

    private static LocalTaxResponse toResponse(LocalTax tax) {
        return new LocalTaxResponse(
                tax.getId(),
                tax.getKind(),
                tax.getName(),
                tax.getIncomeYear(),
                tax.getExemptIncome(),
                toDtos(tax.getBrackets()));
    }
}
