import { Routes } from '@angular/router';
import { roleGuard } from '../auth/data-access/auth.guard';
import { ROLES } from '../auth/data-access/roles.constants';

// Temporada y descuento por efectivo: los cambia solo el administrador (PUT /temporada y PUT /configuracion/pagos)
export const configuracionRoutes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    canActivate: [roleGuard],
    data: { roles: [ROLES.ADMIN] },
    loadComponent: () => import('./feature/configuracion/configuracion').then((m) => m.Configuracion),
  },
];
