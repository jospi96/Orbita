package it.orbita.ecommerce.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.PickupPointRepository;
import it.orbita.ecommerce.dao.ShippingZoneRepository;
import it.orbita.ecommerce.dto.PickupPointRequest;
import it.orbita.ecommerce.dto.PickupPointResponse;
import it.orbita.ecommerce.dto.ShippingRateDto;
import it.orbita.ecommerce.dto.ShippingZoneRequest;
import it.orbita.ecommerce.dto.ShippingZoneResponse;
import it.orbita.ecommerce.entity.PickupPoint;
import it.orbita.ecommerce.entity.ShippingRate;
import it.orbita.ecommerce.entity.ShippingZone;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.ShippingAdminService;
import it.orbita.inventory.dto.WarehouseResponse;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Zone, tariffe e punti di ritiro. I nomi sono univoci per azienda. */
@Service
@Transactional(readOnly = true)
class ShippingAdminServiceImpl implements ShippingAdminService {

    private final ShippingZoneRepository zones;
    private final PickupPointRepository pickupPoints;
    private final WarehouseService warehouses;

    ShippingAdminServiceImpl(
            ShippingZoneRepository zones, PickupPointRepository pickupPoints, WarehouseService warehouses) {
        this.zones = zones;
        this.pickupPoints = pickupPoints;
        this.warehouses = warehouses;
    }

    // --- zone ----------------------------------------------------------------------------------

    @Override
    public List<ShippingZoneResponse> zones() {
        return zones.findAllByOrderByPositionAscNameAsc().stream()
                .map(ShippingAdminServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ShippingZoneResponse createZone(ShippingZoneRequest request) {
        if (zones.existsByNameIgnoreCase(request.name().trim())) {
            throw duplicate("la zona", request.name());
        }
        ShippingZone zone = new ShippingZone(
                request.name(), request.position(), request.allOtherCountries(), request.active(), request.countries());
        zone.replaceRates(rates(zone, request.rates()));
        return toResponse(zones.save(zone));
    }

    @Override
    @Transactional
    public ShippingZoneResponse updateZone(UUID id, ShippingZoneRequest request) {
        ShippingZone zone = findZone(id);
        if (zones.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw duplicate("la zona", request.name());
        }
        zone.update(
                request.name(), request.position(), request.allOtherCountries(), request.active(), request.countries());
        zone.replaceRates(rates(zone, request.rates()));
        return toResponse(zone);
    }

    @Override
    @Transactional
    public void deleteZone(UUID id) {
        zones.delete(findZone(id));
    }

    /** Aggiorna le tariffe esistenti (stesso id) e crea le nuove: chi sta pagando non perde la tariffa scelta. */
    private static List<ShippingRate> rates(ShippingZone zone, List<ShippingRateDto> requested) {
        Map<UUID, ShippingRate> existing =
                zone.getRates().stream().collect(Collectors.toMap(ShippingRate::getId, Function.identity()));
        List<ShippingRate> result = new ArrayList<>();
        for (ShippingRateDto dto : requested) {
            ShippingRate rate = dto.id() == null ? null : existing.get(dto.id());
            if (rate == null) {
                rate = new ShippingRate(
                        dto.name(),
                        dto.basis(),
                        dto.minValue(),
                        dto.maxValue(),
                        dto.price(),
                        dto.freeAbove(),
                        dto.position(),
                        dto.active());
            } else {
                rate.update(
                        dto.name(),
                        dto.basis(),
                        dto.minValue(),
                        dto.maxValue(),
                        dto.price(),
                        dto.freeAbove(),
                        dto.position(),
                        dto.active());
            }
            result.add(rate);
        }
        return result;
    }

    private ShippingZone findZone(UUID id) {
        return zones.findById(id).orElseThrow(() -> new ResourceNotFoundException("Zona di spedizione", id));
    }

    private static ShippingZoneResponse toResponse(ShippingZone zone) {
        return new ShippingZoneResponse(
                zone.getId(),
                zone.getName(),
                zone.getPosition(),
                zone.isAllOtherCountries(),
                zone.isActive(),
                zone.getCountries().stream().sorted().toList(),
                zone.getRates().stream()
                        .map(rate -> new ShippingRateDto(
                                rate.getId(),
                                rate.getName(),
                                rate.getBasis(),
                                rate.getMinValue(),
                                rate.getMaxValue(),
                                rate.getPrice(),
                                rate.getFreeAbove(),
                                rate.getPosition(),
                                rate.isActive()))
                        .toList());
    }

    // --- punti di ritiro -----------------------------------------------------------------------

    @Override
    public List<PickupPointResponse> pickupPoints() {
        Map<UUID, String> names = warehouseNames();
        return pickupPoints.findAllByOrderByPositionAscNameAsc().stream()
                .map(point -> toResponse(point, names))
                .toList();
    }

    @Override
    @Transactional
    public PickupPointResponse createPickupPoint(PickupPointRequest request) {
        Map<UUID, String> names = requireWarehouse(request.warehouseId());
        if (pickupPoints.existsByNameIgnoreCase(request.name().trim())) {
            throw duplicate("il punto di ritiro", request.name());
        }
        PickupPoint point = pickupPoints.save(new PickupPoint(
                request.warehouseId(),
                request.name(),
                request.address(),
                request.openingHours(),
                request.fee(),
                request.position(),
                request.active()));
        return toResponse(point, names);
    }

    @Override
    @Transactional
    public PickupPointResponse updatePickupPoint(UUID id, PickupPointRequest request) {
        PickupPoint point =
                pickupPoints.findById(id).orElseThrow(() -> new ResourceNotFoundException("Punto di ritiro", id));
        Map<UUID, String> names = requireWarehouse(request.warehouseId());
        if (pickupPoints.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw duplicate("il punto di ritiro", request.name());
        }
        point.update(
                request.warehouseId(),
                request.name(),
                request.address(),
                request.openingHours(),
                request.fee(),
                request.position(),
                request.active());
        return toResponse(point, names);
    }

    @Override
    @Transactional
    public void deletePickupPoint(UUID id) {
        pickupPoints.delete(
                pickupPoints.findById(id).orElseThrow(() -> new ResourceNotFoundException("Punto di ritiro", id)));
    }

    private Map<UUID, String> requireWarehouse(UUID warehouseId) {
        Map<UUID, String> names = warehouseNames();
        if (!names.containsKey(warehouseId)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_PICKUP_POINT, "Il magazzino del punto di ritiro non esiste");
        }
        return names;
    }

    private Map<UUID, String> warehouseNames() {
        return warehouses.list().stream().collect(Collectors.toMap(WarehouseResponse::id, WarehouseResponse::name));
    }

    private static PickupPointResponse toResponse(PickupPoint point, Map<UUID, String> warehouseNames) {
        return new PickupPointResponse(
                point.getId(),
                point.getWarehouseId(),
                warehouseNames.get(point.getWarehouseId()),
                point.getName(),
                point.getAddress(),
                point.getOpeningHours(),
                point.getFee(),
                point.getPosition(),
                point.isActive());
    }

    private static BusinessRuleException duplicate(String what, String name) {
        return new BusinessRuleException(EcommerceErrorCode.DUPLICATE_NAME, "Esiste gia' " + what + " " + name.trim());
    }
}
