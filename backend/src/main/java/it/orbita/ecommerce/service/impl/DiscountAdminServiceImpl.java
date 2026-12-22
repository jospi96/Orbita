package it.orbita.ecommerce.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.DiscountCodeRepository;
import it.orbita.ecommerce.dao.DiscountRuleRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.DiscountCodeDto;
import it.orbita.ecommerce.dto.DiscountRuleDto;
import it.orbita.ecommerce.entity.DiscountCode;
import it.orbita.ecommerce.entity.DiscountRule;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.service.DiscountAdminService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Codici sconto e regole automatiche; i codici sono univoci per azienda, senza badare alle maiuscole. */
@Service
@Transactional(readOnly = true)
class DiscountAdminServiceImpl implements DiscountAdminService {

    private final DiscountCodeRepository codes;
    private final DiscountRuleRepository rules;
    private final ShopOrderRepository orders;
    private final ActivityLog activities;

    DiscountAdminServiceImpl(
            DiscountCodeRepository codes,
            DiscountRuleRepository rules,
            ShopOrderRepository orders,
            ActivityLog activities) {
        this.codes = codes;
        this.rules = rules;
        this.orders = orders;
        this.activities = activities;
    }

    @Override
    public List<DiscountCodeDto> codes() {
        return codes.findAllByOrderByCodeAsc().stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public DiscountCodeDto createCode(DiscountCodeDto request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (codes.existsByCode(code)) {
            throw duplicate("il codice " + code);
        }
        activities.record("DISCOUNT_CHANGED", "Codice sconto " + request.code() + " creato");
        return toDto(codes.save(new DiscountCode(values(request))));
    }

    @Override
    @Transactional
    public DiscountCodeDto updateCode(UUID id, DiscountCodeDto request) {
        DiscountCode code = codes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Codice sconto", id));
        String normalized = request.code().trim().toUpperCase(Locale.ROOT);
        if (codes.existsByCodeAndIdNot(normalized, id)) {
            throw duplicate("il codice " + normalized);
        }
        code.update(values(request));
        activities.record("DISCOUNT_CHANGED", "Codice sconto " + request.code() + " modificato");
        return toDto(code);
    }

    @Override
    @Transactional
    public void deleteCode(UUID id) {
        DiscountCode code = codes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Codice sconto", id));
        codes.delete(code);
        activities.record("DISCOUNT_CHANGED", "Codice sconto " + code.getCode() + " eliminato");
    }

    @Override
    public List<DiscountRuleDto> rules() {
        return rules.findAllByOrderByPositionAscNameAsc().stream()
                .map(DiscountAdminServiceImpl::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DiscountRuleDto createRule(DiscountRuleDto request) {
        if (rules.existsByNameIgnoreCase(request.name().trim())) {
            throw duplicate("la regola " + request.name().trim());
        }
        activities.record("DISCOUNT_CHANGED", "Regola di sconto " + request.name() + " creata");
        return toDto(rules.save(new DiscountRule(values(request))));
    }

    @Override
    @Transactional
    public DiscountRuleDto updateRule(UUID id, DiscountRuleDto request) {
        DiscountRule rule = rules.findById(id).orElseThrow(() -> new ResourceNotFoundException("Regola di sconto", id));
        if (rules.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw duplicate("la regola " + request.name().trim());
        }
        rule.update(values(request));
        activities.record("DISCOUNT_CHANGED", "Regola di sconto " + request.name() + " modificata");
        return toDto(rule);
    }

    @Override
    @Transactional
    public void deleteRule(UUID id) {
        DiscountRule rule = rules.findById(id).orElseThrow(() -> new ResourceNotFoundException("Regola di sconto", id));
        rules.delete(rule);
        activities.record("DISCOUNT_CHANGED", "Regola di sconto " + rule.getName() + " eliminata");
    }

    private static DiscountCode.Values values(DiscountCodeDto r) {
        return new DiscountCode.Values(
                r.code(),
                r.description(),
                r.type(),
                r.amount(),
                r.minSubtotal(),
                r.startsAt(),
                r.endsAt(),
                r.maxUses(),
                r.maxUsesPerCustomer(),
                r.active());
    }

    private static DiscountRule.Values values(DiscountRuleDto r) {
        return new DiscountRule.Values(
                r.name(),
                r.kind(),
                r.type(),
                r.amount(),
                r.minSubtotal(),
                r.buyQuantity(),
                r.payQuantity(),
                r.productIds(),
                r.categoryIds(),
                r.startsAt(),
                r.endsAt(),
                r.position(),
                r.active());
    }

    private DiscountCodeDto toDto(DiscountCode code) {
        DiscountCode.Values v = code.values();
        return new DiscountCodeDto(
                code.getId(),
                v.code(),
                v.description(),
                v.type(),
                v.amount(),
                v.minSubtotal(),
                v.startsAt(),
                v.endsAt(),
                v.maxUses(),
                v.maxUsesPerCustomer(),
                v.active(),
                orders.countByDiscountCodeAndStatusNot(v.code(), OrderStatus.CANCELLED));
    }

    private static DiscountRuleDto toDto(DiscountRule rule) {
        DiscountRule.Values v = rule.values();
        return new DiscountRuleDto(
                rule.getId(),
                v.name(),
                v.kind(),
                v.type(),
                v.amount(),
                v.minSubtotal(),
                v.buyQuantity(),
                v.payQuantity(),
                v.productIds(),
                v.categoryIds(),
                v.startsAt(),
                v.endsAt(),
                v.position(),
                v.active());
    }

    private static BusinessRuleException duplicate(String what) {
        return new BusinessRuleException(EcommerceErrorCode.DUPLICATE_NAME, "Esiste gia' " + what);
    }
}
