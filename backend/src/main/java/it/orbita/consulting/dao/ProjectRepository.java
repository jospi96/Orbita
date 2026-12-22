package it.orbita.consulting.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import it.orbita.consulting.entity.Project;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    @Query("select distinct p from Project p left join fetch p.lines order by p.number desc")
    List<Project> findAllWithLines();

    Optional<Project> findByOfferId(UUID offerId);
}
