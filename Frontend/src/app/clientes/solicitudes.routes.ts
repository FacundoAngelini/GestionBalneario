import { Routes } from '@angular/router';
import { roleGuard } from '../auth/data-access/auth.guard';
import { ROLES_SOLICITUDES } from '../auth/data-access/roles.constants';

/** /solicitudes: solicitudes de los clientes (G.2), para ADMIN, GERENTE y ADMINISTRACION. */
export const solicitudesRoutes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    canActivate: [roleGuard],
    data: { roles: ROLES_SOLICITUDES },
    loadComponent: () => import('./feature/solicitudes/solicitudes').then((m) => m.Solicitudes),
  },
];
