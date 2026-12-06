import { Routes } from '@angular/router';
import { roleGuard } from '../auth/data-access/auth.guard';
import { ROLES } from '../auth/data-access/roles.constants';

export const galeriaRoutes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    canActivate: [roleGuard],
    data: { roles: [ROLES.ADMIN, ROLES.GERENTE] },
    loadComponent: () => import('./feature/gestion-galeria/gestion-galeria').then((m) => m.GestionGaleria),
  },
];
