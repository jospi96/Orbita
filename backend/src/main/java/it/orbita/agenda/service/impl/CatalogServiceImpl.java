package it.orbita.agenda.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.ServiceOfferingRepository;
import it.orbita.agenda.dao.SkillRepository;
import it.orbita.agenda.dao.StaffCategoryRepository;
import it.orbita.agenda.dto.CategoryRequest;
import it.orbita.agenda.dto.CategoryResponse;
import it.orbita.agenda.dto.CreateServiceRequest;
import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.dto.SkillRequest;
import it.orbita.agenda.dto.SkillResponse;
import it.orbita.agenda.entity.ServiceOffering;
import it.orbita.agenda.entity.Skill;
import it.orbita.agenda.entity.StaffCategory;
import it.orbita.agenda.mapper.CatalogMapper;
import it.orbita.agenda.service.CatalogService;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class CatalogServiceImpl implements CatalogService {

    private final StaffCategoryRepository categories;
    private final SkillRepository skills;
    private final ServiceOfferingRepository services;
    private final CatalogMapper mapper;

    CatalogServiceImpl(
            StaffCategoryRepository categories,
            SkillRepository skills,
            ServiceOfferingRepository services,
            CatalogMapper mapper) {
        this.categories = categories;
        this.skills = skills;
        this.services = services;
        this.mapper = mapper;
    }

    @Override
    public List<CategoryResponse> listCategories() {
        return mapper.toCategoryResponses(categories.findAllByOrderBySortOrderAsc());
    }

    @Override
    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        return mapper.toResponse(categories.save(new StaffCategory(request.name(), request.sortOrder())));
    }

    @Override
    public List<SkillResponse> listSkills() {
        return mapper.toSkillResponses(skills.findAllByOrderByNameAsc());
    }

    @Override
    @Transactional
    public SkillResponse createSkill(SkillRequest request) {
        if (request.categoryId() != null && !categories.existsById(request.categoryId())) {
            throw new ResourceNotFoundException("Categoria", request.categoryId());
        }
        return mapper.toResponse(skills.save(new Skill(request.name(), request.categoryId())));
    }

    @Override
    public List<ServiceResponse> listServices() {
        return mapper.toServiceResponses(services.findByActiveTrueOrderBySortOrderAscNameAsc());
    }

    @Override
    @Transactional
    public ServiceResponse createService(CreateServiceRequest request) {
        var skillIds = request.requiredSkillIdsOrEmpty();
        long existing = skills.findAllById(skillIds).size();
        if (existing != skillIds.size()) {
            throw new ResourceNotFoundException("Competenza", skillIds);
        }
        ServiceOffering service = new ServiceOffering(
                request.name(),
                request.categoryId(),
                request.price(),
                request.phases().stream().map(mapper::toEntity).toList(),
                skillIds);
        return mapper.toResponse(services.save(service));
    }
}
