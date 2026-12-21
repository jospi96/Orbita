package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.dto.DiscountCodeDto;
import it.orbita.ecommerce.dto.DiscountRuleDto;

/** Codici sconto e regole automatiche del negozio. */
public interface DiscountAdminService {

    List<DiscountCodeDto> codes();

    DiscountCodeDto createCode(DiscountCodeDto request);

    DiscountCodeDto updateCode(UUID id, DiscountCodeDto request);

    void deleteCode(UUID id);

    List<DiscountRuleDto> rules();

    DiscountRuleDto createRule(DiscountRuleDto request);

    DiscountRuleDto updateRule(UUID id, DiscountRuleDto request);

    void deleteRule(UUID id);
}
