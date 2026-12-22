package it.orbita.ecommerce.service.impl;

import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.StorefrontDomainRepository;
import it.orbita.ecommerce.service.ShopLinkService;

@Service
@Transactional(readOnly = true)
class ShopLinkServiceImpl implements ShopLinkService {

    private final StorefrontDomainRepository domains;
    private final String baseUrl;

    ShopLinkServiceImpl(StorefrontDomainRepository domains, @Value("${orbita.shop.base-url:}") String baseUrl) {
        this.domains = domains;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @Override
    public Optional<String> root(UUID storefrontId) {
        return domains.findByStorefrontIdOrderByDomainAsc(storefrontId).stream()
                .findFirst()
                .map(domain -> "https://" + domain.getDomain())
                .or(() -> baseUrl.isBlank() ? Optional.empty() : Optional.of(baseUrl));
    }
}
