package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.MenuItemType;

/**
 * Voce del menu con le sue sottovoci. {@code targetId} e' la categoria o il prodotto di destinazione;
 * {@code labels} l'etichetta per lingua (almeno quella predefinita dell'insegna).
 */
public record MenuNode(
        @NotNull MenuItemType type,
        @Nullable UUID targetId,
        @Nullable @Size(max = 500) String url,
        @NotEmpty Map<String, String> labels,
        @NotNull List<MenuNode> children) {

    public MenuNode {
        children = children == null ? List.of() : children;
    }
}
