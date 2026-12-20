package it.orbita.inventory.service.impl;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.WarehouseRepository;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.dto.WarehouseResponse;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.exception.InventoryErrorCode;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Magazzini: nome univoco; non si cancellano, si disattivano per non perdere lo storico. */
@Service
@Transactional(readOnly = true)
class WarehouseServiceImpl implements WarehouseService {

    private final WarehouseRepository warehouses;

    WarehouseServiceImpl(WarehouseRepository warehouses) {
        this.warehouses = warehouses;
    }

    @Override
    public List<WarehouseResponse> list() {
        return warehouses.findAllByOrderByPriorityAscNameAsc().stream()
                .map(WarehouseServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public WarehouseResponse create(WarehouseRequest request) {
        requireUniqueName(request.name(), null);
        Warehouse warehouse =
                new Warehouse(request.name(), request.address(), request.sellOnline(), request.priority());
        warehouse.update(request.name(), request.address(), request.sellOnline(), request.priority(), request.active());
        return toResponse(warehouses.save(warehouse));
    }

    @Override
    @Transactional
    public WarehouseResponse update(UUID id, WarehouseRequest request) {
        Warehouse warehouse = warehouses.findById(id).orElseThrow(() -> new ResourceNotFoundException("Magazzino", id));
        requireUniqueName(request.name(), id);
        warehouse.update(request.name(), request.address(), request.sellOnline(), request.priority(), request.active());
        return toResponse(warehouse);
    }

    private void requireUniqueName(String name, @Nullable UUID currentId) {
        warehouses
                .findByNameIgnoreCase(name.strip())
                .filter(other -> !other.getId().equals(currentId))
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            InventoryErrorCode.DUPLICATE_WAREHOUSE, "Esiste gia' un magazzino con questo nome");
                });
    }

    static WarehouseResponse toResponse(Warehouse w) {
        return new WarehouseResponse(
                w.getId(), w.getName(), w.getAddress(), w.isSellOnline(), w.getPriority(), w.isActive());
    }
}
