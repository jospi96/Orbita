package it.orbita.product.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.product.entity.AttributeValue;

public interface AttributeValueRepository extends JpaRepository<AttributeValue, UUID> {

    List<AttributeValue> findAllByOrderBySortOrderAscValueAsc();

    List<AttributeValue> findByAttributeIdOrderBySortOrderAscValueAsc(UUID attributeId);

    List<AttributeValue> findByIdIn(Collection<UUID> ids);

    Optional<AttributeValue> findByAttributeIdAndValueIgnoreCase(UUID attributeId, String value);
}
