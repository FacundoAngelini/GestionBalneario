import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { environment } from '../../core/environments/environment';
import { jwtInterceptor } from '../data-access/jwt.interceptors';
import { Login } from './auth-login';

const URL_LOGIN = `${environment.apiUrl}/auth/login`;
const URL_REACTIVACION = `${environment.apiUrl}/auth/reactivacion`;

/** Login y solicitud de reactivación de una cuenta dada de baja (G.2). */
describe('Login', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  let raiz: HTMLElement;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'auth/login', component: Login }]),
        provideHttpClient(withInterceptors([jwtInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/auth/login');
    await terminar();
    raiz = harness.routeNativeElement as HTMLElement;
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  async function terminar() {
    await harness.fixture.whenStable();
    harness.detectChanges();
  }

  function escribir(selector: string, valor: string) {
    const campo = raiz.querySelector(selector) as HTMLInputElement | HTMLTextAreaElement;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
    campo.dispatchEvent(new Event('blur'));
    harness.detectChanges();
  }

  function botonCon(texto: string): HTMLButtonElement {
    return Array.from(raiz.querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement;
  }

  async function ingresar() {
    escribir('input[autocomplete="username"]', 'mgomez');
    escribir('input[autocomplete="current-password"]', 'Segura2026!');
    botonCon('Entrar').click();
    return http.expectOne(URL_LOGIN);
  }

  async function ingresarConCuentaDeBaja() {
    (await ingresar()).flush(
      { status: 403, message: 'Tu cuenta está dada de baja. Podés pedir que la reactiven.', codigo: 'CUENTA_DADA_DE_BAJA' },
      { status: 403, statusText: 'Forbidden' },
    );
    await terminar();
  }

  it('mientras ingresa, el botón lo dice, queda deshabilitado y no pierde el foco', async () => {
    const boton = botonCon('Entrar');
    boton.focus();
    const pedido = await ingresar();
    harness.detectChanges();

    expect(boton.textContent).toContain('Ingresando…');
    expect(boton.getAttribute('aria-disabled')).toBe('true');
    boton.focus();
    expect(document.activeElement).toBe(boton);

    boton.click(); // un segundo click no manda otro pedido
    pedido.flush({ status: 401, message: 'Usuario o contraseña incorrecta' }, { status: 401, statusText: 'Unauthorized' });
    await terminar();
    expect(boton.textContent).toContain('Entrar');
  });

  it('credenciales incorrectas muestran el error de siempre, sin ofrecer la reactivación', async () => {
    (await ingresar()).flush({ status: 401, message: 'Usuario o contraseña incorrecta' }, { status: 401, statusText: 'Unauthorized' });
    await terminar();

    expect(raiz.textContent).toContain('Usuario o contraseña incorrecta');
    expect(raiz.textContent).not.toContain('Solicitar reactivación');
  });

  it('demasiados intentos fallidos (429) indica los minutos de espera', async () => {
    (await ingresar()).flush({ status: 429, message: 'Hiciste demasiadas solicitudes.' }, {
      status: 429, statusText: 'Too Many Requests', headers: { 'Retry-After': '840' },
    });
    await terminar();

    expect(raiz.textContent).toContain('Hiciste demasiados intentos. Probá de nuevo en 14 minutos.');
    expect(raiz.textContent).not.toContain('Solicitar reactivación');
  });

  it('429 sin Retry-After pide probar más tarde', async () => {
    (await ingresar()).flush({ status: 429 }, { status: 429, statusText: 'Too Many Requests' });
    await terminar();
    expect(raiz.textContent).toContain('Hiciste demasiados intentos. Probá de nuevo más tarde.');
  });

  it('un 403 sin el código no abre la solicitud', async () => {
    (await ingresar()).flush({ status: 403, message: 'Otro' }, { status: 403, statusText: 'Forbidden' });
    await terminar();
    expect(raiz.textContent).not.toContain('Solicitar reactivación');
  });

  it('cuenta dada de baja: ofrece la solicitud y la manda con las mismas credenciales, sin JWT', async () => {
    await ingresarConCuentaDeBaja();
    expect(raiz.textContent).toContain('Tu cuenta está dada de baja');

    escribir('textarea', '  Quiero volver  ');
    botonCon('Solicitar reactivación').click();
    const req = http.expectOne(URL_REACTIVACION);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ nombreUsuario: 'mgomez', contrasenia: 'Segura2026!', comentario: 'Quiero volver' });
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({ mensaje: 'Recibimos tu solicitud. Te vamos a avisar por mail cuando la revisen.' }, { status: 201, statusText: 'Created' });
    await terminar();

    expect(raiz.textContent).toContain('Recibimos tu solicitud');
  });

  it('sin comentario manda null', async () => {
    await ingresarConCuentaDeBaja();
    botonCon('Solicitar reactivación').click();
    const req = http.expectOne(URL_REACTIVACION);
    expect(req.request.body.comentario).toBeNull();
    req.flush({ mensaje: 'ok' }, { status: 201, statusText: 'Created' });
    await terminar();
  });

  it('una solicitud ya pendiente (409) muestra el mensaje del backend', async () => {
    await ingresarConCuentaDeBaja();
    botonCon('Solicitar reactivación').click();
    http.expectOne(URL_REACTIVACION).flush(
      { status: 409, message: 'Ya tenés una solicitud de reactivación pendiente. Te vamos a avisar por mail cuando la revisen' },
      { status: 409, statusText: 'Conflict' },
    );
    await terminar();
    expect(raiz.textContent).toContain('Ya tenés una solicitud de reactivación pendiente');
  });

  it('429 indica los minutos de espera', async () => {
    await ingresarConCuentaDeBaja();
    botonCon('Solicitar reactivación').click();
    http.expectOne(URL_REACTIVACION).flush({ status: 429 }, {
      status: 429, statusText: 'Too Many Requests', headers: { 'Retry-After': '600' },
    });
    await terminar();
    expect(raiz.textContent).toContain('Probá de nuevo en 10 minutos');
  });

  it('el comentario de más de 300 caracteres deshabilita el envío', async () => {
    await ingresarConCuentaDeBaja();
    escribir('textarea', 'a'.repeat(301));
    await terminar();
    expect(botonCon('Solicitar reactivación').disabled).toBe(true);
  });

  it('Cancelar cierra el panel', async () => {
    await ingresarConCuentaDeBaja();
    botonCon('Cancelar').click();
    await terminar();
    expect(raiz.textContent).not.toContain('Tu cuenta está dada de baja');
  });
});
