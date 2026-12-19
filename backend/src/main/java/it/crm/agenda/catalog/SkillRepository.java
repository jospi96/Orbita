package it.crm.agenda.catalog;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepository extends JpaRepository<Skill, UUID> {
    List<Skill> findByCategoryId(UUID categoryId);
}
