import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { environment } from '../../core/environments/environment';
import { jwtInterceptor } from '../data-access/jwt.interceptors';
import { OlvideContrasenia } from './auth-olvide-contrasenia';

const URL_OLVIDADA = `${environment.apiUrl}/auth/contrasenia-olvidada`;
const MENSAJE_BACKEND = 'Si el usuario existe, recibirás un email con las instrucciones.';

/** JWT falso y vigente, para comprobar que la llamada pública no lo manda. */
function jwtVigente(): string {
  const payload = btoa(JSON.stringify({ sub: 'mgomez', exp: Math.floor(Date.now() / 1000) + 3600 }));
  return `e30.${payload}.firma`;
}

describe('Olvidé mi contraseña', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'auth/olvide-contrasenia', component: OlvideContrasenia }]),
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

  async function abrir() {
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/auth/olvide-contrasenia', OlvideContrasenia);
    await harness.fixture.whenStable();
    return harness.routeNativeElement as HTMLElement;
  }

  function escribir(raiz: HTMLElement, valor: string) {
    const input = raiz.querySelector('input') as HTMLInputElement;
    input.value = valor;
    input.dispatchEvent(new Event('input'));
    input.dispatchEvent(new Event('blur'));
    harness.detectChanges();
  }

  function boton(raiz: HTMLElement): HTMLButtonElement {
    return raiz.querySelector('button[type="submit"]') as HTMLButtonElement;
  }

  async function enviar(raiz: HTMLElement, usuario: string) {
    escribir(raiz, usuario);
    boton(raiz).click();
    return http.expectOne(URL_OLVIDADA);
  }

  async function terminar() {
    await harness.fixture.whenStable();
    harness.detectChanges();
  }

  it('no deja enviar con el usuario vacío o solo espacios', async () => {
    const raiz = await abrir();

    escribir(raiz, '   ');

    expect(raiz.textContent).toContain('El usuario es obligatorio');
    expect(boton(raiz).disabled).toBe(true);
  });

  it('manda el usuario sin espacios y sin JWT, y muestra el mensaje genérico del backend', async () => {
    localStorage.setItem('jwt_token', jwtVigente());
    const raiz = await abrir();

    const pedido = await enviar(raiz, '  mgomez ');
    harness.detectChanges();
    expect(boton(raiz).textContent).toContain('Enviando…');
    expect(boton(raiz).getAttribute('aria-disabled')).toBe('true');
    expect(pedido.request.method).toBe('POST');
    expect(pedido.request.body).toEqual({ nombreUsuario: 'mgomez' });
    expect(pedido.request.headers.has('Authorization')).toBe(false);
    pedido.flush({ mensaje: MENSAJE_BACKEND });
    await terminar();

    expect(raiz.querySelector('[role="status"]')?.textContent).toContain(MENSAJE_BACKEND);
    expect(raiz.querySelector('form')).toBeNull();
  });

  it('con un usuario inexistente la pantalla queda igual que con uno real', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'noexiste')).flush({ mensaje: MENSAJE_BACKEND });
    await terminar();

    expect(raiz.querySelector('[role="status"]')?.textContent).toContain(MENSAJE_BACKEND);
    expect(raiz.querySelector('[role="alert"]')).toBeNull();
  });

  it('con 429 avisa cuántos minutos esperar según Retry-After', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'mgomez')).flush(
      { message: 'Demasiadas solicitudes' },
      { status: 429, statusText: 'Too Many Requests', headers: { 'Retry-After': '840' } },
    );
    await terminar();

    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('Probá de nuevo en 14 minutos');
    expect(raiz.querySelector('form')).not.toBeNull();
  });

  it('sin conexión lo informa', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'mgomez')).error(new ProgressEvent('error'), { status: 0 });
    await terminar();

    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('No se pudo conectar con el servidor');
  });
});
