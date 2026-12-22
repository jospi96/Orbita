package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.dto.CustomOrderStatusDto;
import it.orbita.ecommerce.dto.OrderSettingsDto;

/** Regole degli ordini (resi, account, avvisi) e stati aggiunti dall'azienda. */
public interface OrderSettingsService {

    OrderSettingsDto get();

    OrderSettingsDto update(OrderSettingsDto request);

    List<CustomOrderStatusDto> statuses();

    CustomOrderStatusDto createStatus(CustomOrderStatusDto request);

    CustomOrderStatusDto updateStatus(UUID id, CustomOrderStatusDto request);

    void deleteStatus(UUID id);
}
