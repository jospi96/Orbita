package it.orbita.support;

import java.util.UUID;

import org.springframework.test.util.ReflectionTestUtils;

import it.orbita.shared.entity.BaseEntity;

/** Utility per i test unitari: assegna un id alle entita' non persistite. */
public final class TestEntities {

    private TestEntities() {}

    public static <T extends BaseEntity> T withId(T entity, UUID id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    public static <T extends BaseEntity> T withRandomId(T entity) {
        return withId(entity, UUID.randomUUID());
    }
}
