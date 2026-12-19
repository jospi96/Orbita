package it.orbita.agenda.service.impl;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.WaitingListRepository;
import it.orbita.agenda.entity.WaitingListEntry;
import it.orbita.agenda.model.WaitingListStatus;
import it.orbita.agenda.service.WaitingListService;
import it.orbita.tenant.service.LocationService;

@Service
@Transactional(readOnly = true)
class WaitingListServiceImpl implements WaitingListService {

    private final WaitingListRepository waitingList;
    private final LocationService locations;

    WaitingListServiceImpl(WaitingListRepository waitingList, LocationService locations) {
        this.waitingList = waitingList;
        this.locations = locations;
    }

    @Override
    @Transactional
    public Optional<UUID> notifyFirstWaiting(UUID locationId, Instant freedSlotStart) {
        ZonedDateTime start = freedSlotStart.atZone(locations.get(locationId).zone());
        Optional<WaitingListEntry> first = waitingList
                .findByLocationIdAndWantedDateAndStatusOrderByCreatedAtAsc(
                        locationId, start.toLocalDate(), WaitingListStatus.WAITING)
                .stream()
                .filter(entry -> entry.covers(start.toLocalTime()))
                .findFirst();
        first.ifPresent(WaitingListEntry::markNotified);
        return first.map(WaitingListEntry::getCustomerId);
    }
}
