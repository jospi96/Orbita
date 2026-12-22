package it.orbita.inventory.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.SpecialOrderRepository;
import it.orbita.inventory.dto.SpecialOrderRequest;
import it.orbita.inventory.dto.SpecialOrderResponse;
import it.orbita.inventory.entity.SpecialOrder;
import it.orbita.inventory.model.SpecialOrderStatus;
import it.orbita.inventory.service.SpecialOrderService;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

@Service
@Transactional(readOnly = true)
class SpecialOrderServiceImpl implements SpecialOrderService {

    private static final Duration RECENTLY_ORDERED = Duration.ofDays(14);

    private final SpecialOrderRepository orders;
    private final Clock clock;

    SpecialOrderServiceImpl(SpecialOrderRepository orders, Clock clock) {
        this.orders = orders;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void request(String reference, List<SpecialOrderRequest> items) {
        if (items.isEmpty() || orders.existsByReference(reference)) {
            return;
        }
        Instant now = clock.instant();
        orders.saveAll(items.stream()
                .map(item -> new SpecialOrder(
                        reference,
                        Strings.trimToNull(item.code()),
                        item.description(),
                        item.quantity(),
                        item.unitCost(),
                        now))
                .toList());
    }

    @Override
    @Transactional
    public void withdraw(String reference) {
        orders.deleteAll(orders.findByReferenceAndStatus(reference, SpecialOrderStatus.OPEN));
    }

    @Override
    @Transactional
    public SpecialOrderResponse changeStatus(UUID id, SpecialOrderStatus status) {
        SpecialOrder order =
                orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Articolo da ordinare", id));
        if (status == SpecialOrderStatus.ORDERED) {
            order.markOrdered(clock.instant());
        } else {
            order.reopen();
        }
        return toResponse(order);
    }

    @Override
    public List<SpecialOrderResponse> list() {
        return Stream.concat(
                        orders.findByStatusOrderByAskedAtAsc(SpecialOrderStatus.OPEN).stream(),
                        orders
                                .findByStatusAndOrderedAtAfterOrderByOrderedAtDesc(
                                        SpecialOrderStatus.ORDERED,
                                        clock.instant().minus(RECENTLY_ORDERED))
                                .stream())
                .map(SpecialOrderServiceImpl::toResponse)
                .toList();
    }

    private static SpecialOrderResponse toResponse(SpecialOrder order) {
        return new SpecialOrderResponse(
                order.getId(),
                order.getReference(),
                order.getCode(),
                order.getDescription(),
                order.getQuantity(),
                order.getUnitCost(),
                order.getStatus(),
                order.getAskedAt(),
                order.getOrderedAt());
    }
}
