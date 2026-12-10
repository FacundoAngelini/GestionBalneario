import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { environment } from '../../core/environments/environment';
import { jwtInterceptor } from '../data-access/jwt.interceptors';
import { Login } from './auth-login';
import { OlvideContrasenia } from './auth-olvide-contrasenia';
import { OlvideUsuario } from './auth-olvide-usuario';

const URL_OLVIDADO = `${environment.apiUrl}/auth/usuario-olvidado`;
const MENSAJE_BACKEND = 'Si el email está registrado, recibirás un correo con tu nombre de usuario.';

/** JWT falso y vigente, para comprobar que la llamada pública no lo manda. */
function jwtVigente(): string {
  const payload = btoa(JSON.stringify({ sub: 'mgomez', exp: Math.floor(Date.now() / 1000) + 3600 }));
  return `e30.${payload}.firma`;
}

describe('Olvidé mi usuario', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'auth/olvide-usuario', component: OlvideUsuario },
          { path: 'auth/olvide-contrasenia', component: OlvideContrasenia },
          { path: 'auth/login', component: Login },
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

  async function abrir(url = '/auth/olvide-usuario') {
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    await harness.fixture.whenStable();
    harness.detectChanges();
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

  async function enviar(raiz: HTMLElement, email: string) {
    escribir(raiz, email);
    boton(raiz).click();
    return http.expectOne(URL_OLVIDADO);
  }

  async function terminar() {
    await harness.fixture.whenStable();
    harness.detectChanges();
  }

  function links(raiz: HTMLElement): string[] {
    return Array.from(raiz.querySelectorAll('a')).map((a) => a.getAttribute('href') ?? '');
  }

  it('no deja enviar con el email vacío o solo espacios', async () => {
    const raiz = await abrir();

    escribir(raiz, '   ');

    expect(raiz.textContent).toContain('El email no puede estar vacío');
    expect(boton(raiz).disabled).toBe(true);
  });

  it('no deja enviar un email sin formato válido', async () => {
    const raiz = await abrir();

    escribir(raiz, 'mgomez.example.com');

    expect(raiz.textContent).toContain('El email no tiene un formato válido');
    expect(boton(raiz).disabled).toBe(true);
  });

  it('manda el email sin JWT y muestra el mensaje genérico del backend', async () => {
    localStorage.setItem('jwt_token', jwtVigente());
    const raiz = await abrir();

    const pedido = await enviar(raiz, 'mgomez@example.com');
    expect(pedido.request.method).toBe('POST');
    expect(pedido.request.body).toEqual({ email: 'mgomez@example.com' });
    expect(pedido.request.headers.has('Authorization')).toBe(false);
    pedido.flush({ mensaje: MENSAJE_BACKEND });
    await terminar();

    expect(raiz.querySelector('[role="status"]')?.textContent).toContain(MENSAJE_BACKEND);
    expect(raiz.querySelector('form')).toBeNull();
  });

  it('con un email no registrado la pantalla queda igual que con uno real', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'noexiste@example.com')).flush({ mensaje: MENSAJE_BACKEND });
    await terminar();

    expect(raiz.querySelector('[role="status"]')?.textContent).toContain(MENSAJE_BACKEND);
    expect(raiz.querySelector('[role="alert"]')).toBeNull();
  });

  it('si el backend no manda mensaje usa uno genérico equivalente', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'mgomez@example.com')).flush(null);
    await terminar();

    expect(raiz.querySelector('[role="status"]')?.textContent).toContain(MENSAJE_BACKEND);
  });

  it('con 429 avisa cuántos minutos esperar según Retry-After', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'mgomez@example.com')).flush(
      { message: 'Demasiadas solicitudes' },
      { status: 429, statusText: 'Too Many Requests', headers: { 'Retry-After': '60' } },
    );
    await terminar();

    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('Probá de nuevo en 1 minuto.');
    expect(raiz.querySelector('form')).not.toBeNull();
  });

  it('con 400 pide revisar el email', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'mgomez@example.com')).flush(
      { message: 'El email no tiene un formato válido' },
      { status: 400, statusText: 'Bad Request' },
    );
    await terminar();

    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('Revisá el email ingresado');
  });

  it('sin conexión lo informa', async () => {
    const raiz = await abrir();

    (await enviar(raiz, 'mgomez@example.com')).error(new ProgressEvent('error'), { status: 0 });
    await terminar();

    expect(raiz.querySelector('[role="alert"]')?.textContent).toContain('No se pudo conectar con el servidor');
  });

  it('tiene links a recuperar la contraseña y a iniciar sesión', async () => {
    const raiz = await abrir();

    expect(links(raiz)).toEqual(expect.arrayContaining(['/auth/olvide-contrasenia', '/auth/login']));
  });

  it('el login lleva a recuperar el usuario', async () => {
    expect(links(await abrir('/auth/login'))).toContain('/auth/olvide-usuario');
  });

  it('la pantalla de recuperar la contraseña lleva a recuperar el usuario', async () => {
    expect(links(await abrir('/auth/olvide-contrasenia'))).toContain('/auth/olvide-usuario');
  });
});
