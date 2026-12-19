package it.crm.identity;

import static it.crm.identity.Permission.*;

import java.util.EnumSet;
import java.util.Set;

/** Ruoli predefiniti creati in ogni tenant. In futuro il tenant potra' crearne di personalizzati. */
public enum SystemRole {

    ADMIN(EnumSet.allOf(Permission.class)),
    MANAGER(EnumSet.of(LOCATIONS_CONFIGURE, CATALOG_CONFIGURE, STAFF_MANAGE, BOOKING_RULES_CONFIGURE,
            AGENDA_VIEW_ALL, AGENDA_EDIT_ALL, AGENDA_EDIT_OWN, BOOKING_REJECT, BOOKING_FORCE,
            ABSENCES_MANAGE, CUSTOMERS_MANAGE, CUSTOMERS_READ)),
    OPERATOR(EnumSet.of(AGENDA_EDIT_OWN, ABSENCES_REQUEST, CUSTOMERS_READ));

    private final Set<Permission> permissions;

    SystemRole(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public Set<Permission> permissions() {
        return Set.copyOf(permissions);
    }
}
