package it.orbita.inventory.service.impl;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.SupplierItemRepository;
import it.orbita.inventory.dao.SupplierRepository;
import it.orbita.inventory.dto.OrderFormatColumnDto;
import it.orbita.inventory.dto.OrderFormatRequest;
import it.orbita.inventory.dto.OrderFormatResponse;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierItemResponse;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.SupplierResponse;
import it.orbita.inventory.entity.OrderFormatColumn;
import it.orbita.inventory.entity.Supplier;
import it.orbita.inventory.entity.SupplierItem;
import it.orbita.inventory.exception.InventoryErrorCode;
import it.orbita.inventory.model.OrderExportField;
import it.orbita.inventory.service.SupplierService;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Fornitori con nome univoco; ogni variante ha al massimo un fornitore abituale. */
@Service
@Transactional(readOnly = true)
class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository suppliers;
    private final SupplierItemRepository items;
    private final VariantLookupService variants;
    private final ActivityLog activities;

    SupplierServiceImpl(
            SupplierRepository suppliers,
            SupplierItemRepository items,
            VariantLookupService variants,
            ActivityLog activities) {
        this.suppliers = suppliers;
        this.items = items;
        this.variants = variants;
        this.activities = activities;
    }

    @Override
    public List<SupplierResponse> list() {
        return suppliers.findAllByOrderByNameAsc().stream()
                .map(SupplierServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public SupplierResponse create(SupplierRequest request) {
        requireUniqueName(request.name(), null);
        Supplier supplier = new Supplier(request.name());
        apply(supplier, request);
        activities.record("SUPPLIER_CHANGED", "Fornitore " + request.name() + " creato");
        return toResponse(suppliers.save(supplier));
    }

    @Override
    @Transactional
    public SupplierResponse update(UUID id, SupplierRequest request) {
        Supplier supplier = find(id);
        requireUniqueName(request.name(), id);
        apply(supplier, request);
        activities.record("SUPPLIER_CHANGED", "Fornitore " + request.name() + " modificato");
        return toResponse(supplier);
    }

    @Override
    public List<SupplierItemResponse> items(@Nullable UUID supplierId, @Nullable UUID variantId) {
        List<SupplierItem> found;
        if (supplierId != null) {
            found = items.findBySupplierId(supplierId).stream()
                    .filter(i -> variantId == null || i.getVariantId().equals(variantId))
                    .toList();
        } else if (variantId != null) {
            found = items.findByVariantId(variantId);
        } else {
            throw new DomainValidationException("Indica il fornitore o la variante");
        }
        return toResponses(found);
    }

    @Override
    @Transactional
    public SupplierItemResponse saveItem(SupplierItemRequest request) {
        find(request.supplierId());
        if (variants.find(List.of(request.variantId())).isEmpty()) {
            throw new BusinessRuleException(InventoryErrorCode.UNKNOWN_VARIANT, "Variante inesistente");
        }
        SupplierItem item = items.findBySupplierIdAndVariantId(request.supplierId(), request.variantId())
                .orElseGet(() -> new SupplierItem(request.supplierId(), request.variantId()));
        boolean preferred = request.preferred()
                || items.findByVariantId(request.variantId()).stream()
                        .noneMatch(other -> other.isPreferred() && !other.equals(item));
        if (preferred) {
            items.findByVariantId(request.variantId()).stream()
                    .filter(other -> !other.equals(item))
                    .forEach(SupplierItem::unsetPreferred);
        }
        item.update(request.supplierCode(), request.purchasePrice(), request.leadTimeDays(), preferred);
        return toResponses(List.of(items.save(item))).getFirst();
    }

    @Override
    @Transactional
    public void deleteItem(UUID id) {
        SupplierItem item =
                items.findById(id).orElseThrow(() -> new ResourceNotFoundException("Articolo fornitore", id));
        items.delete(item);
    }

    @Override
    public OrderFormatResponse orderFormat(UUID supplierId) {
        return toFormat(find(supplierId));
    }

    @Override
    @Transactional
    public OrderFormatResponse saveOrderFormat(UUID supplierId, OrderFormatRequest request) {
        Supplier supplier = find(supplierId);
        Set<OrderExportField> seen = EnumSet.noneOf(OrderExportField.class);
        List<OrderFormatColumn> columns = new ArrayList<>();
        for (OrderFormatColumnDto c : request.columns()) {
            if (!seen.add(c.field())) {
                throw new BusinessRuleException(
                        InventoryErrorCode.INVALID_ORDER_FORMAT, "Un campo compare in piu' colonne del formato");
            }
            columns.add(new OrderFormatColumn(c.field(), c.header().trim()));
        }
        supplier.updateOrderFormat(request.separator(), request.decimalComma(), request.includeHeader(), columns);
        return toFormat(supplier);
    }

    /** Colonne proposte finche' il fornitore non ne sceglie altre. */
    static final List<OrderExportField> DEFAULT_COLUMNS = List.of(
            OrderExportField.SUPPLIER_CODE,
            OrderExportField.VARIANT_CODE,
            OrderExportField.DESCRIPTION,
            OrderExportField.QUANTITY,
            OrderExportField.UNIT_COST);

    /** Colonne effettive del file d'ordine: quelle scelte o le predefinite. */
    static List<OrderFormatColumn> columnsOf(Supplier s) {
        List<OrderFormatColumn> own = s.getOrderColumns();
        return own.isEmpty()
                ? DEFAULT_COLUMNS.stream()
                        .map(f -> new OrderFormatColumn(f, f.defaultHeader()))
                        .toList()
                : own;
    }

    private static OrderFormatResponse toFormat(Supplier s) {
        return new OrderFormatResponse(
                s.getId(),
                s.getOrderSeparator(),
                s.isOrderDecimalComma(),
                s.isOrderHeader(),
                !s.getOrderColumns().isEmpty(),
                columnsOf(s).stream()
                        .map(c -> new OrderFormatColumnDto(c.getField(), c.getHeader()))
                        .toList());
    }

    private Supplier find(UUID id) {
        return suppliers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fornitore", id));
    }

    private void requireUniqueName(String name, @Nullable UUID currentId) {
        suppliers
                .findByNameIgnoreCase(name.strip())
                .filter(other -> !other.getId().equals(currentId))
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            InventoryErrorCode.DUPLICATE_SUPPLIER, "Esiste gia' un fornitore con questo nome");
                });
    }

    private static void apply(Supplier supplier, SupplierRequest r) {
        supplier.update(r.name(), r.email(), r.phone(), r.vatNumber(), r.notes(), r.active());
    }

    private List<SupplierItemResponse> toResponses(List<SupplierItem> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> names =
                suppliers
                        .findAllById(list.stream()
                                .map(SupplierItem::getSupplierId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(Supplier::getId, Supplier::getName));
        Map<UUID, VariantSummary> variantMap =
                variants
                        .find(list.stream()
                                .map(SupplierItem::getVariantId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(VariantSummary::id, Function.identity()));
        return list.stream()
                .map(i -> {
                    VariantSummary v = variantMap.get(i.getVariantId());
                    return new SupplierItemResponse(
                            i.getId(),
                            i.getSupplierId(),
                            names.getOrDefault(i.getSupplierId(), "?"),
                            i.getVariantId(),
                            v == null ? "?" : v.code(),
                            v == null ? "" : v.title(),
                            v == null ? "" : v.label(),
                            i.getSupplierCode(),
                            i.getPurchasePrice(),
                            i.getLeadTimeDays(),
                            i.isPreferred());
                })
                .toList();
    }

    static SupplierResponse toResponse(Supplier s) {
        return new SupplierResponse(
                s.getId(), s.getName(), s.getEmail(), s.getPhone(), s.getVatNumber(), s.getNotes(), s.isActive());
    }
}
