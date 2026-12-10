import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { AuthClient } from './auth-client';
import { roleGuard } from './auth.guard';
import { ROLES } from './roles.constants';

/** roleGuard: deja pasar solo si el usuario tiene alguno de los roles de la ruta. */
describe('roleGuard', () => {
  const rolesUsuario = signal<string[]>([]);

  beforeEach(() => {
    rolesUsuario.set([]);
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthClient, useValue: { roles: rolesUsuario } }],
    });
  });

  function ejecutar(data: Record<string, unknown>) {
    const ruta = { data } as unknown as ActivatedRouteSnapshot;
    return TestBed.runInInjectionContext(() => roleGuard(ruta, {} as RouterStateSnapshot));
  }

  function urlDe(resultado: unknown): string {
    expect(resultado).toBeInstanceOf(UrlTree);
    return TestBed.inject(Router).serializeUrl(resultado as UrlTree);
  }

  it('deja pasar con uno de los roles permitidos', () => {
    rolesUsuario.set([ROLES.CLIENTE, ROLES.GERENTE]);
    expect(ejecutar({ roles: [ROLES.ADMIN, ROLES.GERENTE] })).toBe(true);
  });

  it('sin ninguno de los roles permitidos manda a /no-autorizado', () => {
    rolesUsuario.set([ROLES.CLIENTE]);
    expect(urlDe(ejecutar({ roles: [ROLES.ADMIN, ROLES.GERENTE] }))).toBe('/no-autorizado');
  });

  it('sin sesión (sin roles) manda a /no-autorizado', () => {
    expect(urlDe(ejecutar({ roles: [ROLES.ADMIN] }))).toBe('/no-autorizado');
  });

  it('una ruta sin data.roles no deja pasar a nadie', () => {
    rolesUsuario.set([ROLES.ADMIN]);
    expect(urlDe(ejecutar({}))).toBe('/no-autorizado');
  });
});
