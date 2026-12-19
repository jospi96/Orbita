package it.orbita.agenda.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import it.orbita.agenda.dto.CategoryResponse;
import it.orbita.agenda.dto.ServicePhaseDto;
import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.dto.SkillResponse;
import it.orbita.agenda.entity.ServiceOffering;
import it.orbita.agenda.entity.ServicePhase;
import it.orbita.agenda.entity.Skill;
import it.orbita.agenda.entity.StaffCategory;

/** Conversioni del catalogo: categorie, competenze, servizi. */
@Mapper
public interface CatalogMapper {

    CategoryResponse toResponse(StaffCategory category);

    List<CategoryResponse> toCategoryResponses(List<StaffCategory> categories);

    SkillResponse toResponse(Skill skill);

    List<SkillResponse> toSkillResponses(List<Skill> skills);

    @Mapping(target = "durationMinutes", expression = "java(service.totalDurationMinutes())")
    ServiceResponse toResponse(ServiceOffering service);

    List<ServiceResponse> toServiceResponses(List<ServiceOffering> services);

    ServicePhaseDto toDto(ServicePhase phase);

    default ServicePhase toEntity(ServicePhaseDto dto) {
        return new ServicePhase(dto.name(), dto.durationMinutes(), dto.occupiesOperator());
    }
}
