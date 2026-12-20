package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.dto.MenuNode;

/** Menu di un'insegna, modificato sempre per intero. */
public interface MenuAdminService {

    List<MenuNode> get(UUID storefrontId);

    /** Sostituisce il menu (al massimo tre livelli); l'etichetta nella lingua predefinita e' obbligatoria. */
    List<MenuNode> replace(UUID storefrontId, List<MenuNode> menu);
}
