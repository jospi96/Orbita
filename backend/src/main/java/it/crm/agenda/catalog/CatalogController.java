package it.crm.agenda.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Configurazione catalogo (Admin/Manager). TODO: proteggere con CATALOG_CONFIGURE. */
@RestController
@RequestMapping("/api/agenda")
class CatalogController {

    private final StaffCategoryRepository categories;
    private final SkillRepository skills;
    private final ServiceOfferingRepository services;

    CatalogController(StaffCategoryRepository categories, SkillRepository skills, ServiceOfferingRepository services) {
        this.categories = categories;
        this.skills = skills;
        this.services = services;
    }

    record CategoryDto(UUID id, String name, int sortOrder) {
    }

    record SkillDto(UUID id, String name, UUID categoryId) {
    }

    record PhaseDto(@NotBlank String name, @Positive int durationMinutes, boolean occupiesOperator) {
    }

    record ServiceDto(UUID id, String name, UUID categoryId, BigDecimal price, int durationMinutes,
            List<PhaseDto> phases, Set<UUID> requiredSkillIds) {
        static ServiceDto of(ServiceOffering s) {
            return new ServiceDto(s.getId(), s.getName(), s.getCategoryId(), s.getPrice(), s.totalDurationMinutes(),
                    s.getPhases().stream()
                            .map(p -> new PhaseDto(p.getName(), p.getDurationMinutes(), p.isOccupiesOperator()))
                            .toList(),
                    s.getRequiredSkillIds());
        }
    }

    record CreateServiceRequest(@NotBlank String name, UUID categoryId, @NotNull @PositiveOrZero BigDecimal price,
            @NotEmpty List<@Valid PhaseDto> phases, Set<UUID> requiredSkillIds) {
    }

    @GetMapping("/categories")
    List<CategoryDto> categories() {
        return categories.findAllByOrderBySortOrderAsc().stream()
                .map(c -> new CategoryDto(c.getId(), c.getName(), c.getSortOrder())).toList();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    CategoryDto createCategory(@Valid @RequestBody CategoryDto request) {
        StaffCategory c = categories.save(new StaffCategory(request.name(), request.sortOrder()));
        return new CategoryDto(c.getId(), c.getName(), c.getSortOrder());
    }

    @GetMapping("/skills")
    List<SkillDto> skills() {
        return skills.findAll().stream().map(s -> new SkillDto(s.getId(), s.getName(), s.getCategoryId())).toList();
    }

    @PostMapping("/skills")
    @ResponseStatus(HttpStatus.CREATED)
    SkillDto createSkill(@Valid @RequestBody SkillDto request) {
        Skill s = skills.save(new Skill(request.name(), request.categoryId()));
        return new SkillDto(s.getId(), s.getName(), s.getCategoryId());
    }

    @GetMapping("/services")
    @Transactional(readOnly = true)
    List<ServiceDto> services() {
        return services.findByActiveTrueOrderBySortOrderAsc().stream().map(ServiceDto::of).toList();
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    ServiceDto createService(@Valid @RequestBody CreateServiceRequest request) {
        List<ServicePhase> phases = request.phases().stream()
                .map(p -> new ServicePhase(p.name(), p.durationMinutes(), p.occupiesOperator()))
                .toList();
        Set<UUID> skillIds = request.requiredSkillIds() == null ? Set.of() : request.requiredSkillIds();
        return ServiceDto.of(services.save(
                new ServiceOffering(request.name(), request.categoryId(), request.price(), phases, skillIds)));
    }
}
