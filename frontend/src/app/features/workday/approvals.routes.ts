import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Approvazioni',
    canActivate: [permissionGuard('TEAM_APPROVE', 'PERSONNEL_MANAGE')],
    loadComponent: () => import('./approvals-page').then((m) => m.ApprovalsPage),
  },
] satisfies Routes;
