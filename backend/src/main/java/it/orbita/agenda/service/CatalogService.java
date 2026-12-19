package it.orbita.agenda.service;

import java.util.List;

import it.orbita.agenda.dto.CategoryRequest;
import it.orbita.agenda.dto.CategoryResponse;
import it.orbita.agenda.dto.CreateServiceRequest;
import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.dto.SkillRequest;
import it.orbita.agenda.dto.SkillResponse;

/** Catalogo del tenant corrente: categorie operatore, competenze e servizi. */
public interface CatalogService {

    List<CategoryResponse> listCategories();

    CategoryResponse createCategory(CategoryRequest request);

    List<SkillResponse> listSkills();

    SkillResponse createSkill(SkillRequest request);

    /** Servizi attivi, nell'ordine di visualizzazione. */
    List<ServiceResponse> listServices();

    ServiceResponse createService(CreateServiceRequest request);
}
