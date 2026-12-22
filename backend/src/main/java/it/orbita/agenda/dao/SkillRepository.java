package it.orbita.agenda.dao;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.Skill;

public interface SkillRepository extends JpaRepository<Skill, UUID> {

    List<Skill> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCaseAndCategoryId(String name, @Nullable UUID categoryId);

    List<Skill> findByActiveTrue();

    List<Skill> findByCategoryIdAndActiveTrue(UUID categoryId);
}
