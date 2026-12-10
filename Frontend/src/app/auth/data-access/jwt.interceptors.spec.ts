import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { AuthClient } from './auth-client';
import { jwtInterceptor } from './jwt.interceptors';

const API = environment.apiUrl;

/** jwtInterceptor: el token va solo a nuestra API y nunca a las rutas públicas de auth. */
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

  function autorizacionEn(url: string): string | null {
    http.get(url).subscribe();
    const req = backend.expectOne(url);
    req.flush({});
    return req.request.headers.get('Authorization');
  }

  it('agrega Bearer a los pedidos a nuestra API', () => {
    expect(autorizacionEn(`${API}/reservas`)).toBe('Bearer token-de-prueba');
  });

  it('no lo agrega a las rutas públicas de auth', () => {
    expect(autorizacionEn(`${API}/auth/login`)).toBeNull();
    expect(autorizacionEn(`${API}/auth/refresh`)).toBeNull();
    expect(autorizacionEn(`${API}/auth/reactivacion`)).toBeNull();
  });

  it('no lo manda a otro sitio', () => {
    expect(autorizacionEn('https://otro-sitio.test/api/v1/reservas')).toBeNull();
  });

  it('sin sesión no agrega nada', () => {
    token.set(null);
    expect(autorizacionEn(`${API}/reservas`)).toBeNull();
  });
});
