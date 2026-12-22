package it.orbita.consulting.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.consulting.entity.InternalActivity;

public interface InternalActivityRepository extends JpaRepository<InternalActivity, UUID> {

    List<InternalActivity> findAllByOrderByName();
}
