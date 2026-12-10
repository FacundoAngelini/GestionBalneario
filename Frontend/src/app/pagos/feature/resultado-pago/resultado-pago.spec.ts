import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { environment } from '../../../core/environments/environment';
import {
  INTENTOS_MAXIMOS_CONSULTA_PAGO,
  INTERVALO_CONSULTA_PAGO_MS,
} from '../../../core/constants/pagos.constants';
import { ResultadoPago } from './resultado-pago';

const RESERVA_ID = '7a8b9c0d-1e2f-4a4b-8c6d-e5f6d7c8b9a0';
const PEDIDO_ID = 'a1b2c3d4-e5f6-4a8b-9c0d-1e2f3a4b5c6d';
const URL_RESERVA = `${environment.apiUrl}/reservas/${RESERVA_ID}`;
const URL_PEDIDO = `${environment.apiUrl}/pedidos/${PEDIDO_ID}`;

const reserva = (estadoReserva: string) => ({ publicId: RESERVA_ID, estadoReserva, montoTotal: 45000 });
const pedido = (estadoPedido: string) => ({ publicId: PEDIDO_ID, estadoPedido, total: 12000 });

describe('ResultadoPago', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'pago-exitoso', component: ResultadoPago, data: { retorno: 'exitoso' } },
          { path: 'pago-fallido', component: ResultadoPago, data: { retorno: 'fallido' } },
          { path: 'pago-pendiente', component: ResultadoPago, data: { retorno: 'pendiente' } },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
  });

  async function abrir(url: string): Promise<HTMLElement> {
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url, ResultadoPago);
    return harness.routeNativeElement as HTMLElement;
  }

  function titulo(raiz: HTMLElement): string {
    harness.detectChanges();
    return raiz.querySelector('h1')?.textContent ?? '';
  }

  /** Pasa el intervalo y responde la consulta siguiente. */
  function siguienteConsulta(url: string, cuerpo: object) {
    vi.advanceTimersByTime(INTERVALO_CONSULTA_PAGO_MS);
    http.expectOne(url).flush(cuerpo);
  }

  it('espera mientras la reserva está pendiente y muestra confirmado cuando el backend la confirma', async () => {
    vi.useFakeTimers();
    const raiz = await abrir(`/pago-exitoso?tipo=reserva&id=${RESERVA_ID}`);

    http.expectOne(URL_RESERVA).flush(reserva('PENDIENTE'));
    expect(titulo(raiz)).toContain('Estamos confirmando tu pago');

    siguienteConsulta(URL_RESERVA, reserva('CONFIRMADA'));
    expect(titulo(raiz)).toContain('Pago confirmado');
    expect(raiz.textContent).toContain('Tu reserva quedó confirmada');

    // Confirmado: no consulta más
    vi.advanceTimersByTime(INTERVALO_CONSULTA_PAGO_MS * 3);
    http.expectNone(URL_RESERVA);
  });

  it('no da el pago por hecho por los parámetros de Mercado Pago en la URL', async () => {
    vi.useFakeTimers();
    const raiz = await abrir(
      `/pago-exitoso?tipo=reserva&id=${RESERVA_ID}&status=approved&collection_status=approved&payment_id=123`,
    );

    http.expectOne(URL_RESERVA).flush(reserva('PENDIENTE'));
    expect(titulo(raiz)).not.toContain('Pago confirmado');
    expect(titulo(raiz)).toContain('Estamos confirmando tu pago');

    vi.advanceTimersByTime(INTERVALO_CONSULTA_PAGO_MS);
    http.expectOne(URL_RESERVA).flush(reserva('PENDIENTE'));
  });

  it('al llegar al tope de intentos deja de consultar y ofrece volver a consultar', async () => {
    vi.useFakeTimers();
    const raiz = await abrir(`/pago-pendiente?tipo=pedido&id=${PEDIDO_ID}`);

    http.expectOne(URL_PEDIDO).flush(pedido('PENDIENTE_PAGO'));
    for (let i = 1; i < INTENTOS_MAXIMOS_CONSULTA_PAGO; i++) {
      siguienteConsulta(URL_PEDIDO, pedido('PENDIENTE_PAGO'));
    }
    expect(titulo(raiz)).toContain('Todavía no tenemos la confirmación');

    vi.advanceTimersByTime(INTERVALO_CONSULTA_PAGO_MS * 3);
    http.expectNone(URL_PEDIDO);

    const boton = [...raiz.querySelectorAll('button')].find((b) => b.textContent?.includes('Volver a consultar'));
    boton!.click();
    http.expectOne(URL_PEDIDO).flush(pedido('CONFIRMADO'));
    expect(titulo(raiz)).toContain('Pago confirmado');
    expect(raiz.textContent).toContain('Tu pedido quedó confirmado');
  });

  it('un pedido vuelve a "Mis pedidos"', async () => {
    const raiz = await abrir(`/pago-exitoso?tipo=pedido&id=${PEDIDO_ID}`);
    http.expectOne(URL_PEDIDO).flush(pedido('CONFIRMADO'));
    harness.detectChanges();
    const enlace = [...raiz.querySelectorAll('a')].find((a) => a.textContent?.includes('Ver mis pedidos'));
    expect(enlace?.getAttribute('href')).toBe('/pedidos/mis-pedidos');
  });

  it('un pedido cancelado muestra que el pago no se completó, aunque haya vuelto por pago-exitoso', async () => {
    const raiz = await abrir(`/pago-exitoso?tipo=pedido&id=${PEDIDO_ID}`);

    http.expectOne(URL_PEDIDO).flush(pedido('CANCELADO'));
    expect(titulo(raiz)).toContain('El pago no se completó');
  });

  it('si el webhook ya confirmó, muestra confirmado aunque haya vuelto por pago-fallido', async () => {
    const raiz = await abrir(`/pago-fallido?tipo=reserva&id=${RESERVA_ID}`);

    http.expectOne(URL_RESERVA).flush(reserva('CONFIRMADA'));
    expect(titulo(raiz)).toContain('Pago confirmado');
  });

  it('sin tipo ni id (preferencia vieja) no consulta y muestra el mensaje neutro', async () => {
    const raiz = await abrir('/pago-exitoso?status=approved&external_reference=abc');
    expect(titulo(raiz)).toContain('No pudimos identificar la operación');
    http.expectNone(() => true);
  });

  it('con un id que no es UUID no consulta y muestra el mensaje neutro', async () => {
    const raiz = await abrir('/pago-exitoso?tipo=reserva&id=no-es-un-uuid');
    expect(titulo(raiz)).toContain('No pudimos identificar la operación');
    http.expectNone(() => true);
  });

  it('un 403 corta las consultas y avisa que no es de su cuenta', async () => {
    vi.useFakeTimers();
    const raiz = await abrir(`/pago-exitoso?tipo=reserva&id=${RESERVA_ID}`);

    http.expectOne(URL_RESERVA).flush({}, { status: 403, statusText: 'Forbidden' });
    expect(titulo(raiz)).toContain('No pudimos consultar el pago');
    expect(raiz.textContent).toContain('Esta reserva no es de tu cuenta');

    vi.advanceTimersByTime(INTERVALO_CONSULTA_PAGO_MS * 3);
    http.expectNone(URL_RESERVA);
  });

  it('un error del servidor es pasajero: sigue consultando', async () => {
    vi.useFakeTimers();
    const raiz = await abrir(`/pago-exitoso?tipo=reserva&id=${RESERVA_ID}`);

    http.expectOne(URL_RESERVA).flush({}, { status: 502, statusText: 'Bad Gateway' });
    expect(titulo(raiz)).toContain('Estamos confirmando tu pago');

    siguienteConsulta(URL_RESERVA, reserva('CONFIRMADA'));
    expect(titulo(raiz)).toContain('Pago confirmado');
  });
});
