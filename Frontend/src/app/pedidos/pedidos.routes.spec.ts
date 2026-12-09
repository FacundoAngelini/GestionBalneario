import { Route } from '@angular/router';
import { roleGuard } from '../auth/data-access/auth.guard';
import { ROLES } from '../auth/data-access/roles.constants';
import { pedidosRoutes } from './pedidos.routes';

const ruta = (path: string): Route => {
  const encontrada = pedidosRoutes.find((r) => r.path === path);
  if (!encontrada) throw new Error(`Falta la ruta ${path}`);
  return encontrada;
};
const roles = (path: string): string[] => ruta(path).data?.['roles'] as string[];

describe('pedidosRoutes', () => {
  it('tiene una pantalla por rol, todas con roleGuard y carga diferida', () => {
    expect(pedidosRoutes.map((r) => r.path)).toEqual(['mesas', 'cocina', 'reparto', 'caja', 'mis-pedidos']);
    for (const r of pedidosRoutes) {
      expect(r.canActivate).toEqual([roleGuard]);
      expect(r.loadComponent).toBeTypeOf('function');
    }
  });

  it('el cajero entra a mesas, reparto y caja, pero no a cocina', () => {
    expect(roles('mesas')).toContain(ROLES.CAJERO);
    expect(roles('reparto')).toContain(ROLES.CAJERO);
    expect(roles('caja')).toContain(ROLES.CAJERO);
    expect(roles('cocina')).not.toContain(ROLES.CAJERO);
  });

  it('cada rol operativo entra a su pantalla y no a las de otros', () => {
    expect(roles('mesas')).toContain(ROLES.MOZO);
    expect(roles('cocina')).toEqual(expect.arrayContaining([ROLES.COCINERO]));
    expect(roles('reparto')).toContain(ROLES.REPARTIDOR);
    expect(roles('reparto')).not.toContain(ROLES.MOZO);
    expect(roles('mesas')).not.toContain(ROLES.REPARTIDOR);
    expect(roles('caja')).not.toContain(ROLES.MOZO);
  });

  it('admin y gerente entran a todas las del personal; el cliente solo a la suya', () => {
    for (const path of ['mesas', 'cocina', 'reparto', 'caja']) {
      expect(roles(path)).toEqual(expect.arrayContaining([ROLES.ADMIN, ROLES.GERENTE]));
      expect(roles(path)).not.toContain(ROLES.CLIENTE);
    }
    expect(roles('mis-pedidos')).toEqual([ROLES.CLIENTE]);
  });

  it('las pantallas cargan', async () => {
    for (const r of pedidosRoutes) {
      const componente = await (r.loadComponent as () => Promise<unknown>)();
      expect(componente).toBeTypeOf('function');
    }
  });
});
