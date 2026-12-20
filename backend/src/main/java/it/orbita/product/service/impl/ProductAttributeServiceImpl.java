package it.orbita.product.service.impl;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.AttributeValueRepository;
import it.orbita.product.dao.ProductAttributeRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dao.ProductVariantRepository;
import it.orbita.product.dto.AttributeValueRequest;
import it.orbita.product.dto.AttributeValueResponse;
import it.orbita.product.dto.ProductAttributeRequest;
import it.orbita.product.dto.ProductAttributeResponse;
import it.orbita.product.entity.AttributeValue;
import it.orbita.product.entity.ProductAttribute;
import it.orbita.product.exception.ProductErrorCode;
import it.orbita.product.mapper.ProductMapper;
import it.orbita.product.service.ProductAttributeService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Attributi con nome univoco per azienda e valori univoci per attributo. */
@Service
@Transactional(readOnly = true)
class ProductAttributeServiceImpl implements ProductAttributeService {

    private final ProductAttributeRepository attributes;
    private final AttributeValueRepository values;
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final ProductMapper mapper;

    ProductAttributeServiceImpl(
            ProductAttributeRepository attributes,
            AttributeValueRepository values,
            ProductRepository products,
            ProductVariantRepository variants,
            ProductMapper mapper) {
        this.attributes = attributes;
        this.values = values;
        this.products = products;
        this.variants = variants;
        this.mapper = mapper;
    }

    @Override
    public List<ProductAttributeResponse> list() {
        Map<UUID, List<AttributeValueResponse>> byAttribute = values.findAllByOrderBySortOrderAscValueAsc().stream()
                .map(mapper::toResponse)
                .collect(Collectors.groupingBy(AttributeValueResponse::attributeId));
        return attributes.findAllByOrderBySortOrderAscNameAsc().stream()
                .map(attribute -> toResponse(attribute, byAttribute.getOrDefault(attribute.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional
    public ProductAttributeResponse create(ProductAttributeRequest request) {
        requireUniqueName(request.name(), null);
        ProductAttribute attribute =
                attributes.save(new ProductAttribute(request.name().trim(), request.sortOrder()));
        return toResponse(attribute, List.of());
    }

    @Override
    @Transactional
    public ProductAttributeResponse update(UUID id, ProductAttributeRequest request) {
        ProductAttribute attribute = find(id);
        requireUniqueName(request.name(), id);
        attribute.update(request.name().trim(), request.sortOrder());
        return toResponse(attribute, mapper.toValueResponses(values.findByAttributeIdOrderBySortOrderAscValueAsc(id)));
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        ProductAttribute attribute = find(id);
        if (products.usesAttribute(id)) {
            throw new BusinessRuleException(ProductErrorCode.IN_USE, "L'attributo e' usato da almeno un prodotto");
        }
        values.deleteAll(values.findByAttributeIdOrderBySortOrderAscValueAsc(id));
        attributes.delete(attribute);
    }

    @Override
    @Transactional
    public AttributeValueResponse addValue(UUID attributeId, AttributeValueRequest request) {
        find(attributeId);
        requireUniqueValue(attributeId, request.value(), null);
        return mapper.toResponse(
                values.save(new AttributeValue(attributeId, request.value().trim(), request.sortOrder())));
    }

    @Override
    @Transactional
    public AttributeValueResponse updateValue(UUID attributeId, UUID valueId, AttributeValueRequest request) {
        AttributeValue value = findValue(attributeId, valueId);
        requireUniqueValue(attributeId, request.value(), valueId);
        value.update(request.value().trim(), request.sortOrder());
        return mapper.toResponse(value);
    }

    @Override
    @Transactional
    public void deleteValue(UUID attributeId, UUID valueId) {
        AttributeValue value = findValue(attributeId, valueId);
        if (variants.usesValue(valueId)) {
            throw new BusinessRuleException(ProductErrorCode.IN_USE, "Il valore e' usato da almeno una variante");
        }
        values.delete(value);
    }

    private ProductAttribute find(UUID id) {
        return attributes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Attributo", id));
    }

    private AttributeValue findValue(UUID attributeId, UUID valueId) {
        return values.findById(valueId)
                .filter(value -> value.getAttributeId().equals(attributeId))
                .orElseThrow(() -> new ResourceNotFoundException("Valore dell'attributo", valueId));
    }

    private void requireUniqueName(String name, UUID currentId) {
        attributes
                .findByNameIgnoreCase(name.trim())
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(
                            ProductErrorCode.DUPLICATE_NAME, "Esiste gia' l'attributo " + existing.getName());
                });
    }

    private void requireUniqueValue(UUID attributeId, String value, UUID currentId) {
        values.findByAttributeIdAndValueIgnoreCase(attributeId, value.trim())
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(
                            ProductErrorCode.DUPLICATE_NAME, "Esiste gia' il valore " + existing.getValue());
                });
    }

    private static ProductAttributeResponse toResponse(
            ProductAttribute attribute, List<AttributeValueResponse> attributeValues) {
        return new ProductAttributeResponse(
                attribute.getId(), attribute.getName(), attribute.getSortOrder(), attributeValues);
    }
}
