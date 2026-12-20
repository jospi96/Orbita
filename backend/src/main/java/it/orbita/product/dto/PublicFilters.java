package it.orbita.product.dto;

import java.util.List;
import java.util.UUID;

/** Scelte offerte dai filtri del negozio: marchi e attributi con i loro valori. */
public record PublicFilters(List<Brand> brands, List<Attribute> attributes) {

    public record Brand(UUID id, String name) {}

    public record Attribute(UUID id, String name, List<Value> values) {}

    public record Value(UUID id, String value) {}
}
