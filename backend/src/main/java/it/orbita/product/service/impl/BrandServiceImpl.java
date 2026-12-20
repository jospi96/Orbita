package it.orbita.product.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.BrandRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dto.BrandRequest;
import it.orbita.product.dto.BrandResponse;
import it.orbita.product.entity.Brand;
import it.orbita.product.exception.ProductErrorCode;
import it.orbita.product.mapper.ProductMapper;
import it.orbita.product.service.BrandService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Marchi con nome univoco (senza distinzione di maiuscole) per azienda. */
@Service
@Transactional(readOnly = true)
class BrandServiceImpl implements BrandService {

    private final BrandRepository brands;
    private final ProductRepository products;
    private final ProductMapper mapper;

    BrandServiceImpl(BrandRepository brands, ProductRepository products, ProductMapper mapper) {
        this.brands = brands;
        this.products = products;
        this.mapper = mapper;
    }

    @Override
    public List<BrandResponse> list() {
        return mapper.toBrandResponses(brands.findAllByOrderByNameAsc());
    }

    @Override
    @Transactional
    public BrandResponse create(BrandRequest request) {
        requireUniqueName(request.name(), null);
        return mapper.toResponse(brands.save(new Brand(request.name().trim())));
    }

    @Override
    @Transactional
    public BrandResponse update(UUID id, BrandRequest request) {
        Brand brand = find(id);
        requireUniqueName(request.name(), id);
        brand.rename(request.name().trim());
        return mapper.toResponse(brand);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Brand brand = find(id);
        if (products.existsByBrandId(id)) {
            throw new BusinessRuleException(ProductErrorCode.IN_USE, "Il marchio e' usato da almeno un prodotto");
        }
        brands.delete(brand);
    }

    private Brand find(UUID id) {
        return brands.findById(id).orElseThrow(() -> new ResourceNotFoundException("Marchio", id));
    }

    private void requireUniqueName(String name, UUID currentId) {
        brands.findByNameIgnoreCase(name.trim())
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(
                            ProductErrorCode.DUPLICATE_NAME, "Esiste gia' il marchio " + existing.getName());
                });
    }
}
