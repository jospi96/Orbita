import { inject } from '@angular/core';
import { Router, Routes } from '@angular/router';
import { AuthSession } from '@core/auth/auth-session';
import { ecommerceHome, homePath } from '@core/auth/home-path';
import { TemplateHost } from '@layout/template-host';

/**
 * Ogni feature porta le sue rotte e viene caricata solo quando serve. Il layout e' quello del
 * template scelto nel tema (vedi layout/template.registry.ts). Le guardie stanno nelle rotte della
 * feature.
 */
export const routes: Routes = [
  {
    path: '',
    component: TemplateHost,
    children: [
      {
        path: '',
        pathMatch: 'full',
        // Pagina iniziale secondo i moduli dell'azienda (un negozio non ha l'agenda).
        redirectTo: () => inject(Router).parseUrl(homePath(inject(AuthSession))),
      },
      { path: 'prenota', loadChildren: () => import('@features/booking/booking.routes') },
      { path: 'login', loadChildren: () => import('@features/login/login.routes') },
      { path: 'agenda', loadChildren: () => import('@features/agenda/agenda.routes') },
      {
        // E-commerce: negozio online (ordini, spedizioni, sconti, insegne...) e catalogo prodotti.
        path: 'ecommerce',
        children: [
          {
            path: '',
            pathMatch: 'full',
            redirectTo: () => inject(Router).parseUrl(ecommerceHome(inject(AuthSession))),
          },
          {
            path: 'negozio',
            loadChildren: () => import('@features/storefront/storefront.routes'),
          },
          { path: 'catalogo', loadChildren: () => import('@features/catalog/catalog.routes') },
          {
            path: 'fatturazione',
            loadChildren: () => import('@features/billing/billing.routes'),
          },
          { path: 'marketing', loadChildren: () => import('@features/marketing/marketing.routes') },
          {
            path: 'integrazioni',
            loadChildren: () => import('@features/integrations/integrations.routes'),
          },
          { path: 'report', loadChildren: () => import('@features/reports/reports.routes') },
        ],
      },
      // Indirizzi di prima della sezione E-commerce.
      { path: 'catalogo', redirectTo: 'ecommerce/catalogo' },
      { path: 'negozio', redirectTo: 'ecommerce/negozio' },
      {
        path: 'magazzino',
        loadChildren: () => import('@features/inventory/inventory.routes'),
      },
      { path: 'personale', loadChildren: () => import('@features/personnel/personnel.routes') },
      { path: 'cedolini', loadChildren: () => import('@features/payroll/payroll.routes') },
      { path: 'dotazioni', loadChildren: () => import('@features/equipment/equipment.routes') },
      { path: 'consulenza', loadChildren: () => import('@features/consulting/consulting.routes') },
      { path: 'area', loadChildren: () => import('@features/workday/area.routes') },
      {
        path: 'approvazioni',
        loadChildren: () => import('@features/workday/approvals.routes'),
      },
      { path: 'assistenza', loadChildren: () => import('@features/support/support.routes') },
      { path: 'gestione', loadChildren: () => import('@features/salon-admin/salon-admin.routes') },
      { path: 'utenti', loadChildren: () => import('@features/users/users.routes') },
      { path: 'account', loadChildren: () => import('@features/account/account.routes') },
      { path: 'impostazioni', loadChildren: () => import('@features/settings/settings.routes') },
    ],
  },
  // Negozio online: pubblico, con un layout proprio (non la barra dello staff).
  { path: 'shop', loadChildren: () => import('@features/shop/shop.routes') },
  // Offerta di consulenza aperta dal cliente con il link segreto: nessun accesso e nessun menu.
  {
    path: 'offerta/:token',
    title: 'Offerta',
    loadComponent: () => import('@features/consulting/public-offer').then((m) => m.PublicOffer),
  },
  // Ore da confermare aperte dal cliente con il link segreto.
  {
    path: 'ore/:token',
    title: 'Ore da confermare',
    loadComponent: () => import('@features/consulting/public-hours').then((m) => m.PublicHours),
  },
  { path: '**', redirectTo: '' },
];
