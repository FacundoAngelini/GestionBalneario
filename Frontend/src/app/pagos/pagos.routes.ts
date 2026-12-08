import { Routes } from '@angular/router';
import { roleGuard } from '../auth/data-access/auth.guard';
import { ROLES } from '../auth/data-access/roles.constants';
import { ROUTE_SEGMENTS } from '../core/constants/route-segments.constants';
import { RetornoMercadoPago } from './data-access/estado-pago-model';

// Pantallas a las que vuelve Mercado Pago. Las tres usan el mismo componente:
// la ruta solo cambia el texto de espera; el resultado lo da siempre el backend.
const resultadoPago = () =>
  import('./feature/resultado-pago/resultado-pago').then((m) => m.ResultadoPago);

const ruta = (path: string, retorno: RetornoMercadoPago) => ({
  path,
  canActivate: [roleGuard],
  data: { roles: [ROLES.CLIENTE], retorno },
  loadComponent: resultadoPago,
});

export const pagosRoutes: Routes = [
  ruta(ROUTE_SEGMENTS.pagoExitoso, 'exitoso'),
  ruta(ROUTE_SEGMENTS.pagoFallido, 'fallido'),
  ruta(ROUTE_SEGMENTS.pagoPendiente, 'pendiente'),
  {
    path: ROUTE_SEGMENTS.pagosADevolver,
    canActivate: [roleGuard],
    data: { roles: [ROLES.ADMIN, ROLES.GERENTE] },
    loadComponent: () =>
      import('./feature/pagos-a-devolver/pagos-a-devolver').then((m) => m.PagosADevolver),
  },
];
