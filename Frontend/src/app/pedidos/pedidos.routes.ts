import { Routes } from '@angular/router';
import { roleGuard } from '../auth/data-access/auth.guard';
import {
  ROLES_PEDIDOS_CAJA,
  ROLES_PEDIDOS_CLIENTE,
  ROLES_PEDIDOS_COCINA,
  ROLES_PEDIDOS_MESAS,
  ROLES_PEDIDOS_REPARTO,
} from '../auth/data-access/roles.constants';
import { ROUTE_SEGMENTS } from '../core/constants/route-segments.constants';

/**
 * Pantallas de pedidos, una por rol (F.0). Cada una vive en pedidos/feature/<pantalla> y se completa en su
 * propio archivo: este archivo y app.routes.ts no se tocan para eso. Los roles coinciden con el backend.
 */
export const pedidosRoutes: Routes = [
  {
    path: ROUTE_SEGMENTS.mesas,
    canActivate: [roleGuard],
    data: { roles: ROLES_PEDIDOS_MESAS },
    loadComponent: () => import('./feature/mesas/mesas').then((m) => m.Mesas),
  },
  {
    path: ROUTE_SEGMENTS.cocina,
    canActivate: [roleGuard],
    data: { roles: ROLES_PEDIDOS_COCINA },
    loadComponent: () => import('./feature/cocina/cocina').then((m) => m.Cocina),
  },
  {
    path: ROUTE_SEGMENTS.reparto,
    canActivate: [roleGuard],
    data: { roles: ROLES_PEDIDOS_REPARTO },
    loadComponent: () => import('./feature/reparto/reparto').then((m) => m.Reparto),
  },
  {
    path: ROUTE_SEGMENTS.caja,
    canActivate: [roleGuard],
    data: { roles: ROLES_PEDIDOS_CAJA },
    loadComponent: () => import('./feature/caja/caja').then((m) => m.Caja),
  },
  {
    path: ROUTE_SEGMENTS.misPedidos,
    canActivate: [roleGuard],
    data: { roles: ROLES_PEDIDOS_CLIENTE },
    loadComponent: () => import('./feature/mis-pedidos/mis-pedidos').then((m) => m.MisPedidos),
  },
];
