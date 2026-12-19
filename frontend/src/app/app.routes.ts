import { Routes } from '@angular/router';
import { DefaultLayout } from '@layout/default-layout/default-layout';

/**
 * Ogni feature porta le sue rotte e viene caricata solo quando serve: un modulo nuovo e' una riga
 * in piu' qui, senza toccare gli altri. Le guardie stanno nelle rotte della feature.
 */
export const routes: Routes = [
  {
    path: '',
    component: DefaultLayout,
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'prenota' },
      { path: 'prenota', loadChildren: () => import('@features/booking/booking.routes') },
      { path: 'login', loadChildren: () => import('@features/login/login.routes') },
      { path: 'agenda', loadChildren: () => import('@features/agenda/agenda.routes') },
      { path: 'admin', loadChildren: () => import('@features/admin/admin.routes') },
      { path: 'impostazioni', loadChildren: () => import('@features/settings/settings.routes') },
    ],
  },
  { path: '**', redirectTo: 'prenota' },
];
