import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { environment } from '../../core/environments/environment';
import { jwtInterceptor } from '../data-access/jwt.interceptors';
import { Restablecer } from './auth-restablecer';

@Component({ template: 'login' })
class LoginFalso {}

const URL_RESET = `${environment.apiUrl}/auth/resetear-contrasenia`;
const VALIDA = 'NuevaClave1!';

/** JWT falso y vigente, para comprobar que la llamada pública no lo manda. */
function jwtVigente(): string {
  const payload = btoa(JSON.stringify({ sub: 'mgomez', exp: Math.floor(Date.now() / 1000) + 3600 }));
  return `e30.${payload}.firma`;
}

describe('Restablecer contraseña', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'auth/restablecer-contrasenia', component: Restablecer },
          { path: 'auth/login', component: LoginFalso },
        ]),
        provideHttpClient(withInterceptors([jwtInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  async function abrir(url: string) {
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url, Restablecer);
    await harness.fixture.whenStable();
    return harness.routeNativeElement as HTMLElement;
  }

  function escribir(raiz: HTMLElement, indice: number, valor: string) {
    const input = raiz.querySelectorAll('input')[indice] as HTMLInputElement;
    input.value = valor;
    input.dispatchEvent(new Event('input'));
    input.dispatchEvent(new Event('blur'));
    harness.detectChanges();
  }

  function boton(raiz: HTMLElement): HTMLButtonElement {
    return raiz.querySelector('button[type="submit"]') as HTMLButtonElement;
  }

  it('sin token muestra enlace inválido y no muestra el formulario', async () => {
    const raiz = await abrir('/auth/restablecer-contrasenia');

    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('no es válido');
    expect(raiz.querySelector('form')).toBeNull();
    expect(raiz.querySelector('a[href="/auth/olvide-contrasenia"]')).not.toBeNull();
  });

  it('quita el token de la barra de direcciones', async () => {
    await abrir('/auth/restablecer-contrasenia?token=abc-123');

    expect(TestBed.inject(Router).url).toBe('/auth/restablecer-contrasenia');
  });

  it('no deja enviar si la contraseña no cumple las reglas del backend', async () => {
    const raiz = await abrir('/auth/restablecer-contrasenia?token=abc-123');

    escribir(raiz, 0, 'sinmayuscula1!');
    escribir(raiz, 1, 'sinmayuscula1!');

    expect(raiz.textContent).toContain('Debe incluir al menos una mayúscula');
    expect(boton(raiz).disabled).toBe(true);
  });

  it('no deja enviar si la confirmación no coincide', async () => {
    const raiz = await abrir('/auth/restablecer-contrasenia?token=abc-123');

    escribir(raiz, 0, VALIDA);
    escribir(raiz, 1, 'OtraClave1!');

    expect(raiz.textContent).toContain('Las contraseñas no coinciden');
    expect(boton(raiz).disabled).toBe(true);
  });

  it('envía token y contraseña sin JWT y vuelve al login', async () => {
    localStorage.setItem('jwt_token', jwtVigente());
    const raiz = await abrir('/auth/restablecer-contrasenia?token=abc-123');

    escribir(raiz, 0, VALIDA);
    escribir(raiz, 1, VALIDA);
    expect(boton(raiz).disabled).toBe(false);
    boton(raiz).click();

    const pedido = http.expectOne(URL_RESET);
    expect(pedido.request.method).toBe('POST');
    expect(pedido.request.body).toEqual({ token: 'abc-123', nuevaContrasenia: VALIDA });
    expect(pedido.request.headers.has('Authorization')).toBe(false);
    pedido.flush({ mensaje: 'Contraseña actualizada correctamente.' });
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/auth/login');
  });

  it('si el backend rechaza el token muestra su mensaje', async () => {
    const raiz = await abrir('/auth/restablecer-contrasenia?token=vencido');

    escribir(raiz, 0, VALIDA);
    escribir(raiz, 1, VALIDA);
    boton(raiz).click();

    http.expectOne(URL_RESET).flush(
      { message: 'El enlace expiró. Solicite uno nuevo' },
      { status: 400, statusText: 'Bad Request' },
    );
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('El enlace expiró');
    expect(TestBed.inject(Router).url).toBe('/auth/restablecer-contrasenia');
  });
});
