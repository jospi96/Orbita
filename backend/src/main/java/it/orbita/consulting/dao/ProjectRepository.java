package it.orbita.consulting.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.consulting.entity.Project;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    @Query("select distinct p from Project p left join fetch p.lines order by p.number desc")
    List<Project> findAllWithLines();

    /** Commesse in cui la persona ha almeno una riga. */
    @Query("select p from Project p where exists (select 1 from Project q join q.lines l"
            + " where q.id = p.id and l.employeeId = :employeeId) order by p.number")
    List<Project> findByConsultant(@Param("employeeId") UUID employeeId);

    Optional<Project> findByOfferId(UUID offerId);
}
