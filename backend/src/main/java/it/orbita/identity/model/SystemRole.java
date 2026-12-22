package it.orbita.identity.model;

import java.util.EnumSet;
import java.util.Set;

/** Ruoli predefiniti creati in ogni tenant. In futuro il tenant potra' crearne di personalizzati. */
public enum SystemRole {
    ADMIN(EnumSet.allOf(Permission.class)),
    MANAGER(EnumSet.of(
            Permission.LOCATIONS_CONFIGURE,
            Permission.CATALOG_CONFIGURE,
            Permission.STAFF_MANAGE,
            Permission.BOOKING_RULES_CONFIGURE,
            Permission.AGENDA_VIEW_ALL,
            Permission.AGENDA_EDIT_ALL,
            Permission.AGENDA_EDIT_OWN,
            Permission.BOOKING_REJECT,
            Permission.BOOKING_FORCE,
            Permission.ABSENCES_MANAGE,
            Permission.CUSTOMERS_MANAGE,
            Permission.CUSTOMERS_READ,
            Permission.PRODUCTS_MANAGE,
            Permission.EXTENSIONS_MANAGE,
            Permission.INVENTORY_MANAGE,
            Permission.STOREFRONT_MANAGE,
            Permission.INVOICES_MANAGE,
            Permission.INVOICES_READ,
            Permission.REPORTS_VIEW,
            Permission.MARKETING_MANAGE,
            Permission.INTEGRATIONS_MANAGE)),
    OPERATOR(EnumSet.of(Permission.AGENDA_EDIT_OWN, Permission.ABSENCES_REQUEST, Permission.CUSTOMERS_READ));

    private final Set<Permission> permissions;

    SystemRole(Set<Permission> permissions) {
        this.permissions = Set.copyOf(permissions);
    }

    public Set<Permission> permissions() {
        return permissions;
    }
}
