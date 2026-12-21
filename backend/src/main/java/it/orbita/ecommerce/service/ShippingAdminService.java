package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.dto.PickupPointRequest;
import it.orbita.ecommerce.dto.PickupPointResponse;
import it.orbita.ecommerce.dto.ShippingZoneRequest;
import it.orbita.ecommerce.dto.ShippingZoneResponse;

/** Zone e tariffe di spedizione, punti di ritiro. */
public interface ShippingAdminService {

    List<ShippingZoneResponse> zones();

    ShippingZoneResponse createZone(ShippingZoneRequest request);

    ShippingZoneResponse updateZone(UUID id, ShippingZoneRequest request);

    void deleteZone(UUID id);

    List<PickupPointResponse> pickupPoints();

    PickupPointResponse createPickupPoint(PickupPointRequest request);

    PickupPointResponse updatePickupPoint(UUID id, PickupPointRequest request);

    void deletePickupPoint(UUID id);
}
