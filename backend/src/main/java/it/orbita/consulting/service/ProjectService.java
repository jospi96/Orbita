package it.orbita.consulting.service;

import java.util.List;
import java.util.UUID;

import it.orbita.consulting.dto.ProjectRequest;
import it.orbita.consulting.dto.ProjectResponse;

/** Commesse con consulenti, tariffe e budget. */
public interface ProjectService {

    /** Tutte, dalla piu' recente. */
    List<ProjectResponse> list();

    ProjectResponse create(ProjectRequest request);

    ProjectResponse update(UUID id, ProjectRequest request);

    ProjectResponse close(UUID id);

    ProjectResponse reopen(UUID id);
}
