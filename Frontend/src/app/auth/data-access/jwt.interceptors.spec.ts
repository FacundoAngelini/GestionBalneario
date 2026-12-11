import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { AuthClient } from './auth-client';
import { jwtInterceptor } from './jwt.interceptors';

const API = environment.apiUrl;

/** jwtInterceptor: el token va solo a nuestra API y nunca a las rutas públicas (método y ruta exactos). */
describe('jwtInterceptor', () => {
  const token = signal<string | null>(null);
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    token.set('token-de-prueba');
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([jwtInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthClient, useValue: { accessToken: token } },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  function autorizacionEn(url: string, metodo = 'GET'): string | null {
    http.request(metodo, url).subscribe();
    const req = backend.expectOne(url);
    req.flush({});
    return req.request.headers.get('Authorization');
  }

  it('agrega Bearer a los pedidos a nuestra API', () => {
    expect(autorizacionEn(`${API}/reservas`)).toBe('Bearer token-de-prueba');
  });

  // La misma lista que SecurityConfig (RutasPublicasTest en el backend), menos el webhook
  it.each([
    ['POST', '/auth/login'],
    ['POST', '/auth/register'],
    ['POST', '/auth/refresh'],
    ['POST', '/auth/contrasenia-olvidada'],
    ['POST', '/auth/resetear-contrasenia'],
    ['POST', '/auth/usuario-olvidado'],
    ['POST', '/auth/reactivacion'],
    ['GET', '/productos/disponibles'],
    ['GET', '/recursos/catalogo'],
    ['GET', '/temporada'],
    ['GET', '/galeria'],
    ['GET', '/mapa'],
  ])('no lo agrega a la ruta pública %s %s', (metodo, ruta) => {
    expect(autorizacionEn(`${API}${ruta}`, metodo)).toBeNull();
  });

  it('los parámetros de la URL no cambian que una ruta sea pública', () => {
    expect(autorizacionEn(`${API}/recursos/catalogo?fechaInicio=2027-01-10`)).toBeNull();
  });

  it.each([
    ['POST', '/auth/logout'],
    ['PUT', '/temporada'],
    ['POST', '/galeria'],
    ['DELETE', '/galeria/1'],
    ['PUT', '/mapa'],
    ['DELETE', '/mapa'],
    ['GET', '/productos'],
    ['GET', '/recursos/disponibles'],
  ])('lo agrega a %s %s, vecina de una pública', (metodo, ruta) => {
    expect(autorizacionEn(`${API}${ruta}`, metodo)).toBe('Bearer token-de-prueba');
  });

  it('no lo manda a otro sitio', () => {
    expect(autorizacionEn('https://otro-sitio.test/api/v1/reservas')).toBeNull();
  });

  it('sin sesión no agrega nada', () => {
    token.set(null);
    expect(autorizacionEn(`${API}/reservas`)).toBeNull();
  });
});
