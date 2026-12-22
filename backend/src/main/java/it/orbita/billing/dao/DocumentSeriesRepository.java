package it.orbita.billing.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.billing.entity.DocumentSeries;

public interface DocumentSeriesRepository extends JpaRepository<DocumentSeries, UUID> {

    List<DocumentSeries> findAllByOrderByTypeAscNameAsc();
}
