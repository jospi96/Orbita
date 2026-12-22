import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Area personale',
    canActivate: [permissionGuard('TIMESHEET_OWN', 'ABSENCES_OWN', 'EQUIPMENT_OWN')],
    loadComponent: () => import('./area-page').then((m) => m.AreaPage),
  },
] satisfies Routes;
