package it.orbita.ecommerce.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.MenuItemRepository;
import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.dto.MenuNode;
import it.orbita.ecommerce.entity.MenuItem;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.MenuAdminService;
import it.orbita.product.dto.PublicCategory;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class MenuAdminServiceImpl implements MenuAdminService {

    private static final int MAX_DEPTH = 3;
    private static final int MAX_ITEMS = 200;

    private final MenuItemRepository items;
    private final StorefrontRepository storefronts;
    private final PublicCatalogService catalog;

    MenuAdminServiceImpl(MenuItemRepository items, StorefrontRepository storefronts, PublicCatalogService catalog) {
        this.items = items;
        this.storefronts = storefronts;
        this.catalog = catalog;
    }

    @Override
    public List<MenuNode> get(UUID storefrontId) {
        requireStorefront(storefrontId);
        List<MenuItem> all = items.findByStorefrontIdOrderByPositionAsc(storefrontId);
        return tree(all, null);
    }

    @Override
    @Transactional
    public List<MenuNode> replace(UUID storefrontId, List<MenuNode> menu) {
        Storefront storefront = requireStorefront(storefrontId);
        Set<UUID> categoryIds = catalog.categories(storefront.getDefaultLanguage()).stream()
                .map(PublicCategory::id)
                .collect(Collectors.toSet());
        validate(menu, 1, storefront, categoryIds, new int[] {0});

        List<MenuItem> old = items.findByStorefrontIdOrderByPositionAsc(storefrontId);
        old.forEach(item -> item.moveUnder(null));
        items.saveAllAndFlush(old);
        items.deleteAll(old);
        items.flush();

        save(storefrontId, null, menu);
        return get(storefrontId);
    }

    private void save(UUID storefrontId, UUID parentId, List<MenuNode> nodes) {
        for (int i = 0; i < nodes.size(); i++) {
            MenuNode node = nodes.get(i);
            MenuItem saved = items.save(
                    new MenuItem(storefrontId, parentId, i, node.type(), node.targetId(), node.url(), node.labels()));
            save(storefrontId, saved.getId(), node.children());
        }
    }

    private void validate(
            List<MenuNode> nodes, int depth, Storefront storefront, Set<UUID> categoryIds, int[] counter) {
        if (depth > MAX_DEPTH) {
            throw invalid("Il menu puo' avere al massimo " + MAX_DEPTH + " livelli");
        }
        for (MenuNode node : nodes) {
            if (++counter[0] > MAX_ITEMS) {
                throw invalid("Il menu puo' avere al massimo " + MAX_ITEMS + " voci");
            }
            String label = validateLabels(node, storefront);
            validateTarget(node, label, storefront, categoryIds);
            validate(node.children(), depth + 1, storefront, categoryIds, counter);
        }
    }

    /** Restituisce l'etichetta nella lingua predefinita, obbligatoria; le altre devono essere lingue dell'insegna. */
    private static String validateLabels(MenuNode node, Storefront storefront) {
        String defaultLabel = node.labels().get(storefront.getDefaultLanguage());
        if (defaultLabel == null || defaultLabel.isBlank()) {
            throw invalid("Ogni voce ha bisogno dell'etichetta in " + storefront.getDefaultLanguage());
        }
        for (Map.Entry<String, String> label : node.labels().entrySet()) {
            if (!storefront.getLanguages().contains(label.getKey())
                    || label.getValue().isBlank()) {
                throw invalid("Etichetta non valida per la lingua " + label.getKey());
            }
        }
        return defaultLabel;
    }

    private void validateTarget(MenuNode node, String label, Storefront storefront, Set<UUID> categoryIds) {
        UUID target = node.targetId();
        switch (node.type()) {
            case CATEGORY -> {
                if (target == null || !categoryIds.contains(target)) {
                    throw invalid("La categoria della voce '" + label + "' non esiste");
                }
            }
            case PRODUCT -> {
                if (target == null
                        || catalog.findAll(List.of(target), storefront.getDefaultLanguage())
                                .isEmpty()) {
                    throw invalid("Il prodotto della voce '" + label + "' non e' pubblicato online");
                }
            }
            case LINK -> {
                String url = node.url();
                boolean safe =
                        url != null && (url.startsWith("https://") || url.startsWith("http://") || url.startsWith("/"));
                if (!safe) {
                    throw invalid("Il link della voce '" + label + "' deve iniziare con https://, http:// o /");
                }
            }
            default -> {
                // HOME non ha una destinazione da controllare.
            }
        }
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(EcommerceErrorCode.INVALID_MENU, message);
    }

    private static List<MenuNode> tree(List<MenuItem> all, UUID parentId) {
        List<MenuNode> result = new ArrayList<>();
        for (MenuItem item : all) {
            boolean here = parentId == null ? item.getParentId() == null : parentId.equals(item.getParentId());
            if (here) {
                result.add(new MenuNode(
                        item.getType(), item.getTargetId(), item.getUrl(), item.getLabels(), tree(all, item.getId())));
            }
        }
        return result;
    }

    private Storefront requireStorefront(UUID id) {
        return storefronts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Insegna", id));
    }
}
