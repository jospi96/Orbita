package it.orbita.identity.model;

import java.util.EnumSet;
import java.util.Set;

import it.orbita.tenant.model.ModuleCode;

/**
 * Profili predefiniti, uguali in ogni azienda e non modificabili. Quelli su misura li crea l'azienda
 * ({@code AccessProfile}).
 */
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
            Permission.SUPPORT_MANAGE,
            Permission.PRODUCTS_MANAGE,
            Permission.EXTENSIONS_MANAGE,
            Permission.INVENTORY_MANAGE,
            Permission.STOREFRONT_MANAGE,
            Permission.INVOICES_MANAGE,
            Permission.INVOICES_READ,
            Permission.REPORTS_VIEW,
            Permission.MARKETING_MANAGE,
            Permission.INTEGRATIONS_MANAGE,
            Permission.ORDERS_MANAGE,
            Permission.QUOTES_MANAGE,
            Permission.DISCOUNTS_MANAGE,
            Permission.PERSONNEL_MANAGE,
            Permission.ABSENCES_OWN,
            Permission.TEAM_APPROVE,
            Permission.EQUIPMENT_OWN,
            Permission.EXPENSES_OWN,
            Permission.PAYSLIPS_OWN,
            Permission.EXPENSES_MANAGE,
            Permission.EQUIPMENT_MANAGE,
            Permission.CONSULTING_MANAGE,
            Permission.CONSULTING_BILLING,
            Permission.TIMESHEET_OWN)),
    OPERATOR(EnumSet.of(
            Permission.AGENDA_EDIT_OWN,
            Permission.ABSENCES_REQUEST,
            Permission.CUSTOMERS_READ,
            Permission.SUPPORT_MANAGE)),
    /** Agenda di tutti, senza configurare il salone. */
    RECEPTIONIST(EnumSet.of(
            Permission.AGENDA_VIEW_ALL,
            Permission.AGENDA_EDIT_ALL,
            Permission.BOOKING_REJECT,
            Permission.CUSTOMERS_MANAGE,
            Permission.CUSTOMERS_READ,
            Permission.SUPPORT_MANAGE)),
    /** Negozio online, catalogo e magazzino. */
    SHOP_MANAGER(EnumSet.of(
            Permission.STOREFRONT_MANAGE,
            Permission.ORDERS_MANAGE,
            Permission.QUOTES_MANAGE,
            Permission.DISCOUNTS_MANAGE,
            Permission.PRODUCTS_MANAGE,
            Permission.INVENTORY_MANAGE,
            Permission.SUPPORT_MANAGE,
            Permission.REPORTS_VIEW)),
    /** Ordini, resi, preventivi e assistenza, senza toccare catalogo e configurazione. */
    ORDER_CLERK(EnumSet.of(Permission.ORDERS_MANAGE, Permission.QUOTES_MANAGE, Permission.SUPPORT_MANAGE)),
    WAREHOUSE_KEEPER(EnumSet.of(Permission.INVENTORY_MANAGE, Permission.EQUIPMENT_MANAGE)),
    /** Fatture, corrispettivi e report. */
    ACCOUNTANT(EnumSet.of(
            Permission.INVOICES_MANAGE,
            Permission.INVOICES_READ,
            Permission.CONSULTING_BILLING,
            Permission.EXPENSES_MANAGE,
            Permission.REPORTS_VIEW)),
    /** Persone, contratti e stipendi. */
    HUMAN_RESOURCES(EnumSet.of(
            Permission.PERSONNEL_MANAGE,
            Permission.SALARIES_MANAGE,
            Permission.PAYROLL_MANAGE,
            Permission.ABSENCES_OWN,
            Permission.EQUIPMENT_OWN,
            Permission.EXPENSES_OWN,
            Permission.PAYSLIPS_OWN,
            Permission.EXPENSES_MANAGE,
            Permission.TIMESHEET_OWN)),
    /** Offerte, commesse e approvazioni del proprio gruppo: vede le tariffe, non gli stipendi. */
    PROJECT_LEAD(EnumSet.of(
            Permission.CONSULTING_LEAD,
            Permission.TEAM_APPROVE,
            Permission.ABSENCES_OWN,
            Permission.EQUIPMENT_OWN,
            Permission.EXPENSES_OWN,
            Permission.PAYSLIPS_OWN,
            Permission.TIMESHEET_OWN)),
    /** Solo la propria area: ore, ferie, permessi, dotazioni e note spese. */
    CONSULTANT(EnumSet.of(
            Permission.ABSENCES_OWN,
            Permission.EQUIPMENT_OWN,
            Permission.EXPENSES_OWN,
            Permission.PAYSLIPS_OWN,
            Permission.TIMESHEET_OWN));

    private final Set<Permission> permissions;

    SystemRole(Set<Permission> permissions) {
        this.permissions = Set.copyOf(permissions);
    }

    public Set<Permission> permissions() {
        return permissions;
    }

    /** Vero se il ruolo ha senso con questi moduli: per esempio l'operatore serve solo con l'agenda. */
    public boolean usefulWith(Set<ModuleCode> active) {
        return this == ADMIN
                || permissions.stream()
                        .anyMatch(permission -> permission.moduleSpecific() && permission.availableWith(active));
    }
}
