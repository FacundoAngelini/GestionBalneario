import { CanMatchFn, Routes } from '@angular/router';
import { authGuard, guestGuard } from './auth/data-access/auth.guard';
import { ROUTE_SEGMENTS } from './core/constants/route-segments.constants';
import { AuthClient } from './auth/data-access/auth-client';
import { inject } from '@angular/core';
import { productosPublicRoutes } from './productos/productos.routes';
import { pagosRoutes } from './pagos/pagos.routes';
const soloVisitantes: CanMatchFn = () =>
  !(inject(AuthClient)).usuarioLogueado();

export const routes: Routes = [
  {
    path: ROUTE_SEGMENTS.auth,
    canActivate: [guestGuard],
    loadChildren: () => import('./auth/features/auth.routes').then(m => m.authRoutes)
  },

  // Pantalla de error
  {
    path: ROUTE_SEGMENTS.unauthorized,
    loadComponent: () => import('./core/UI/unauthorized').then(m => m.Unauthorized)
  },

  // Zona pública: no pide sesión (inicio con fotos y servicios)
  {
    path: '',
    loadComponent: () => import('./shared/public-layout/public-layout').then(m => m.PublicLayout),
    children: [
      {
        path: '',
        pathMatch: 'full',
        loadComponent: () => import('./core/UI/inicio/inicio').then(m => m.Inicio)
      },
      {
       path: ROUTE_SEGMENTS.productos,
       canMatch: [soloVisitantes],
       loadChildren: () =>
       import('./productos/productos.routes')
      .then(m => m.productosPublicRoutes)
      },
      {
        path: ROUTE_SEGMENTS.catalogo,
        loadComponent: () =>
        import('./recursos/features/catalogo/catalogo').then((m) => m.Catalogo)
      },
    ]
  },

  // Zona privada: pide sesión
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./shared/main/main').then(m => m.Main),
    children: [
      {
        path: ROUTE_SEGMENTS.panel,
        loadComponent: () => import('./core/UI/panel/panel').then(m => m.Panel)
      },
      {
        path: ROUTE_SEGMENTS.perfil,
        loadComponent: () => import('./usuarios/feature/perfil/perfil').then(m => m.Perfil)
      },
      {
        path: ROUTE_SEGMENTS.recursos,
        loadChildren: () => import('./recursos/recursos.routes').then(m => m.recursosRoutes)
      },
      {
        path: ROUTE_SEGMENTS.productos,
        loadChildren: () =>
          import('./productos/productos.routes').then((m) => m.productosPrivateRoutes)
      },
      {
        path: ROUTE_SEGMENTS.reservas,
        loadChildren: () => import('./reservas/reservas-routes').then((m) => m.reservasRoutes)
      },
      {
        path: ROUTE_SEGMENTS.clientes,
        loadChildren: () => import('./clientes/clientes.routes').then(m => m.clientesRoutes)
      },
      {
        path: ROUTE_SEGMENTS.solicitudes,
        loadChildren: () => import('./clientes/solicitudes.routes').then(m => m.solicitudesRoutes)
      },
    {
        path: ROUTE_SEGMENTS.empleados,
        loadChildren: () => import('./empleados/empleados.routes').then(m => m.empleadosRoutes)
      },
      {
        path: ROUTE_SEGMENTS.galeria,
        loadChildren: () => import('./galeria/galeria.routes').then(m => m.galeriaRoutes)
      },
      {
        path: ROUTE_SEGMENTS.configuracion,
        loadChildren: () => import('./configuracion/configuracion.routes').then(m => m.configuracionRoutes)
      },
      // Pedidos: cada pantalla por rol se completa en pedidos/feature, sin tocar este archivo
      {
        path: ROUTE_SEGMENTS.pedidos,
        loadChildren: () => import('./pedidos/pedidos.routes').then(m => m.pedidosRoutes)
      },
      ...pagosRoutes
    ]
  },
  {
    path: '**',
    loadComponent: () => import('./core/UI/not-found/not-found').then(m => m.NotFound)
  }
];
