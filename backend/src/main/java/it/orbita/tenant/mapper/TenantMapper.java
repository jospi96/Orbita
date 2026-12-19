package it.orbita.tenant.mapper;

import java.util.List;

import org.mapstruct.Mapper;

import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.OpeningHoursDto;
import it.orbita.tenant.dto.SectorProfileResponse;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.entity.Location;
import it.orbita.tenant.entity.OpeningHours;
import it.orbita.tenant.entity.SectorProfile;
import it.orbita.tenant.entity.Tenant;

/** Conversioni entita' -> DTO del modulo Tenant. */
@Mapper
public interface TenantMapper {

    TenantResponse toResponse(Tenant tenant);

    SectorProfileResponse toResponse(SectorProfile profile);

    List<SectorProfileResponse> toSectorProfileResponses(List<SectorProfile> profiles);

    List<TenantResponse> toTenantResponses(List<Tenant> tenants);

    LocationResponse toResponse(Location location);

    List<LocationResponse> toLocationResponses(List<Location> locations);

    OpeningHoursDto toDto(OpeningHours hours);

    default OpeningHours toEntity(OpeningHoursDto dto) {
        return new OpeningHours(dto.dayOfWeek(), dto.opensAt(), dto.closesAt());
    }
}
