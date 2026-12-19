package it.orbita.agenda.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.Skill;

public interface SkillRepository extends JpaRepository<Skill, UUID> {

    List<Skill> findAllByOrderByNameAsc();

    List<Skill> findByActiveTrue();

    List<Skill> findByCategoryIdAndActiveTrue(UUID categoryId);
}
