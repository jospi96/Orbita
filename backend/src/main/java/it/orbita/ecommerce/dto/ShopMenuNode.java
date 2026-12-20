package it.orbita.ecommerce.dto;

import java.util.List;

/** Voce di menu pronta per la pagina: {@code path} e' relativo al negozio, {@code external} per i link liberi. */
public record ShopMenuNode(String label, String path, boolean external, List<ShopMenuNode> children) {}
