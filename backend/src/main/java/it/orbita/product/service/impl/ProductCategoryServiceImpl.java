package it.orbita.product.service.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.ProductCategoryRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dto.ProductCategoryRequest;
import it.orbita.product.dto.ProductCategoryResponse;
import it.orbita.product.entity.ProductCategory;
import it.orbita.product.exception.ProductErrorCode;
import it.orbita.product.service.ProductCategoryService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Categorie ad albero: nomi univoci tra fratelli, nessun ciclo tra padre e figli. */
@Service
@Transactional(readOnly = true)
class ProductCategoryServiceImpl implements ProductCategoryService {

    static final String PATH_SEPARATOR = " > ";

    private final ProductCategoryRepository categories;
    private final ProductRepository products;

    ProductCategoryServiceImpl(ProductCategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    @Override
    public List<ProductCategoryResponse> list() {
        List<ProductCategory> all = categories.findAllByOrderBySortOrderAscNameAsc();
        Map<UUID, ProductCategory> byId =
                all.stream().collect(Collectors.toMap(ProductCategory::getId, Function.identity()));
        return all.stream()
                .map(category -> toResponse(category, byId))
                .sorted(Comparator.comparing(ProductCategoryResponse::path, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    @Transactional
    public ProductCategoryResponse create(ProductCategoryRequest request) {
        Map<UUID, ProductCategory> byId = all();
        requireParent(request.parentId(), null, byId);
        requireUniqueAmongSiblings(request.name(), request.parentId(), null, byId);
        ProductCategory saved =
                categories.save(new ProductCategory(request.name().trim(), request.parentId(), request.sortOrder()));
        byId.put(saved.getId(), saved);
        return toResponse(saved, byId);
    }

    @Override
    @Transactional
    public ProductCategoryResponse update(UUID id, ProductCategoryRequest request) {
        Map<UUID, ProductCategory> byId = all();
        ProductCategory category = byId.get(id);
        if (category == null) {
            throw new ResourceNotFoundException("Categoria", id);
        }
        requireParent(request.parentId(), id, byId);
        requireUniqueAmongSiblings(request.name(), request.parentId(), id, byId);
        category.update(request.name().trim(), request.parentId(), request.sortOrder());
        return toResponse(category, byId);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Map<UUID, ProductCategory> byId = all();
        ProductCategory category = byId.get(id);
        if (category == null) {
            throw new ResourceNotFoundException("Categoria", id);
        }
        if (byId.values().stream().anyMatch(child -> id.equals(child.getParentId()))) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_CATEGORY_PARENT, "La categoria ha delle sottocategorie");
        }
        products.unlinkCategory(id);
        categories.delete(category);
    }

    private Map<UUID, ProductCategory> all() {
        return categories.findAllByOrderBySortOrderAscNameAsc().stream()
                .collect(Collectors.toMap(ProductCategory::getId, Function.identity(), (a, b) -> a, HashMap::new));
    }

    /** Il padre deve esistere e non essere la categoria stessa o una sua discendente. */
    private static void requireParent(
            @Nullable UUID parentId, @Nullable UUID currentId, Map<UUID, ProductCategory> byId) {
        Set<UUID> seen = new HashSet<>();
        UUID cursor = parentId;
        while (cursor != null) {
            ProductCategory parent = byId.get(cursor);
            if (parent == null) {
                throw new ResourceNotFoundException("Categoria", cursor);
            }
            if (cursor.equals(currentId) || !seen.add(cursor)) {
                throw new BusinessRuleException(
                        ProductErrorCode.INVALID_CATEGORY_PARENT,
                        "Una categoria non puo' stare dentro se stessa o una sua sottocategoria");
            }
            cursor = parent.getParentId();
        }
    }

    private static void requireUniqueAmongSiblings(
            String name, @Nullable UUID parentId, @Nullable UUID currentId, Map<UUID, ProductCategory> byId) {
        boolean taken = byId.values().stream()
                .filter(other -> !other.getId().equals(currentId))
                .filter(other -> Objects.equals(other.getParentId(), parentId))
                .anyMatch(other -> other.getName().equalsIgnoreCase(name.trim()));
        if (taken) {
            throw new BusinessRuleException(
                    ProductErrorCode.DUPLICATE_NAME,
                    "Esiste gia' la categoria " + name.trim() + " allo stesso livello");
        }
    }

    static String path(ProductCategory category, Map<UUID, ProductCategory> byId) {
        List<String> names = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        ProductCategory cursor = category;
        while (cursor != null && seen.add(cursor.getId())) {
            names.addFirst(cursor.getName());
            cursor = cursor.getParentId() == null ? null : byId.get(cursor.getParentId());
        }
        return String.join(PATH_SEPARATOR, names);
    }

    private static ProductCategoryResponse toResponse(ProductCategory category, Map<UUID, ProductCategory> byId) {
        return new ProductCategoryResponse(
                category.getId(),
                category.getName(),
                category.getParentId(),
                category.getSortOrder(),
                path(category, byId));
    }
}
