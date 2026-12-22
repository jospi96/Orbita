package it.orbita.ecommerce.service.impl;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.VatRuleRepository;
import it.orbita.ecommerce.dto.VatRuleDto;
import it.orbita.ecommerce.entity.VatRule;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.VatTreatment;
import it.orbita.ecommerce.service.VatRuleService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.util.Strings;

@Service
@Transactional(readOnly = true)
class VatRuleServiceImpl implements VatRuleService {

    private final VatRuleRepository rules;
    private final ActivityLog activities;

    VatRuleServiceImpl(VatRuleRepository rules, ActivityLog activities) {
        this.rules = rules;
        this.activities = activities;
    }

    @Override
    public List<VatRuleDto> list() {
        return rules.findAll().stream()
                .sorted(Comparator.comparing(VatRule::getCountry, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(VatRuleServiceImpl::toDto)
                .toList();
    }

    @Override
    @Transactional
    public List<VatRuleDto> replace(List<VatRuleDto> requested) {
        Set<String> countries = new HashSet<>();
        for (VatRuleDto rule : requested) {
            validate(rule);
            if (!countries.add(String.valueOf(rule.country()))) {
                throw invalid("C'e' piu' di una regola per " + name(rule));
            }
        }
        rules.deleteAll();
        rules.flush();
        rules.saveAll(requested.stream().map(VatRuleServiceImpl::toEntity).toList());
        rules.flush();
        activities.record("VAT_RULES_CHANGED", "Regole IVA per paese modificate");
        return list();
    }

    private static void validate(VatRuleDto rule) {
        if ("IT".equals(rule.country())) {
            throw invalid("Per l'Italia vale sempre l'aliquota del prodotto");
        }
        if (rule.consumerTreatment() == VatTreatment.DESTINATION && rule.standardRate() == null) {
            throw invalid("Manca l'aliquota ordinaria per " + name(rule));
        }
        if (rule.consumerTreatment() == VatTreatment.EXEMPT && Strings.trimToNull(rule.consumerNature()) == null
                || rule.businessTreatment() == VatTreatment.EXEMPT
                        && Strings.trimToNull(rule.businessNature()) == null) {
            throw invalid("Una vendita senza IVA vuole il codice natura: manca per " + name(rule));
        }
        if (rule.businessTreatment() == VatTreatment.DESTINATION) {
            throw invalid("L'IVA del paese di destinazione vale solo per i privati");
        }
    }

    private static String name(VatRuleDto rule) {
        return rule.country() == null ? "gli altri paesi" : rule.country();
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(EcommerceErrorCode.INVALID_VAT_RULE, message);
    }

    private static VatRule toEntity(VatRuleDto rule) {
        return new VatRule(
                rule.country(),
                new VatRule.Consumer(
                        rule.consumerTreatment(),
                        rule.standardRate(),
                        rule.reducedRate(),
                        Strings.trimToNull(rule.consumerNature()),
                        Strings.trimToNull(rule.consumerNote())),
                new VatRule.Business(
                        rule.businessTreatment(),
                        Strings.trimToNull(rule.businessNature()),
                        Strings.trimToNull(rule.businessNote())));
    }

    private static VatRuleDto toDto(VatRule rule) {
        VatRule.Consumer consumer = rule.getConsumer();
        VatRule.Business business = rule.getBusiness();
        return new VatRuleDto(
                rule.getCountry(),
                consumer.treatment(),
                consumer.standardRate(),
                consumer.reducedRate(),
                consumer.nature(),
                consumer.note(),
                business.treatment(),
                business.nature(),
                business.note());
    }
}
