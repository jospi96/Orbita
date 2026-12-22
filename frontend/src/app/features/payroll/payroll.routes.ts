import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Cedolini',
    canActivate: [permissionGuard('PAYROLL_MANAGE')],
    loadComponent: () => import('./payroll-page').then((m) => m.PayrollPage),
  },
] satisfies Routes;
