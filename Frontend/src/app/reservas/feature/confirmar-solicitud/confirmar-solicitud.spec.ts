import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { environment } from '../../../core/environments/environment';
import { aIso } from '../../../core/utils/fechas';
import { RecursoCatalogo } from '../../../recursos/data-access/recurso-model';
import { SeleccionReserva } from '../../data-access/seleccion-reserva';
import { ConfirmarSolicitud, irAMercadoPago } from './confirmar-solicitud';

const URL_RESERVAS = `${environment.apiUrl}/reservas`;

function enDias(n: number): string {
  const hoy = new Date();
  return aIso(new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + n));
}

const recurso = { publicId: 'recurso-1', nombre: 'Carpa 1', tipo: 'CARPA', sectorNombre: 'Norte', precios: [{ modalidad: 'DIA', precio: 1000, fechaVigencia: '2000-01-01', fechaCaducada: '2100-12-31' }] } as unknown as RecursoCatalogo;

describe('ConfirmarSolicitud', () => {
  let fixture: ComponentFixture<ConfirmarSolicitud>;
  let http: HttpTestingController;
  let seleccion: SeleccionReserva;

  async function abrir(inicio: string): Promise<HTMLElement> {
    seleccion = TestBed.inject(SeleccionReserva);
    seleccion.periodo.set({ fechaInicio: inicio, fechaFin: inicio, modalidad: 'DIA' });
    seleccion.elegidos.set([recurso]);
    fixture = TestBed.createComponent(ConfirmarSolicitud);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function radio(raiz: HTMLElement, valor: string): HTMLInputElement | null {
    return raiz.querySelector(`input[type="radio"][value="${valor}"]`);
  }

  function enviar(raiz: HTMLElement): void {
    raiz.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  const condiciones = (raiz: HTMLElement) =>
    Array.from(raiz.querySelectorAll('form .seccion')).at(-1)!.textContent!.replace(/\s+/g, ' ');

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-11T10:00:00-03:00'));
    TestBed.configureTestingModule({
      imports: [ConfirmarSolicitud],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthClient, useValue: { publicId: signal('cliente-1') } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
    vi.restoreAllMocks();
  });

  it('por defecto se paga online y redirige a Mercado Pago', async () => {
    const abrirMp = vi.spyOn(irAMercadoPago, 'abrir').mockImplementation(() => undefined);
    const raiz = await abrir(enDias(1));
    expect(radio(raiz, 'ONLINE')!.checked).toBe(true);
    const totalAntes = raiz.querySelector('.total')!.textContent;
    expect(totalAntes).toContain('1.000');

    enviar(raiz);
    const req = http.expectOne(`${URL_RESERVAS}/checkout-online`);
    expect(req.request.body).toMatchObject({ clientePublicId: 'cliente-1', recursosPublicIds: ['recurso-1'] });
    req.flush({ reservaPublicId: 'r1', pagoPublicId: 'p1', urlMercadoPago: 'https://mp.test/pagar', montoTotal: 1000, mensaje: '' });
    await fixture.whenStable();

    expect(abrirMp).toHaveBeenCalledWith('https://mp.test/pagar');
    expect(seleccion.elegidos()).toEqual([]);

    // Hasta que el navegador cambia de página, la pantalla sigue mostrando lo reservado
    fixture.detectChanges();
    expect(raiz.querySelector('.lista-recursos')!.textContent).toContain('Carpa 1');
    expect(raiz.querySelector('.datos')!.textContent).toContain('1 día');
    expect(raiz.querySelector('.total')!.textContent).toBe(totalAntes);
    expect(radio(raiz, 'BALNEARIO')).not.toBeNull();
    expect(raiz.querySelector('button[type=submit]')!.textContent).toContain('Abriendo Mercado Pago…');
  });

  it('con inicio dentro de 2 días se puede elegir pagar en el balneario', async () => {
    const raiz = await abrir(enDias(2));
    const balneario = radio(raiz, 'BALNEARIO')!;
    balneario.click();
    fixture.detectChanges();

    enviar(raiz);
    const req = http.expectOne(`${URL_RESERVAS}/sin-pago`);
    req.flush({ publicId: 'abcdef12-3456-7890-abcd-ef1234567890', estadoReserva: 'PENDIENTE', modalidad: 'DIA', fechaInicio: enDias(2), fechaFin: enDias(2), montoTotal: 1000 });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(raiz.textContent).toContain('¡Reserva registrada!');
    // El código corto, el mismo que se busca en Gestión
    expect(raiz.querySelector('.codigo')!.textContent).toBe('abcdef12');
  });

  it('con inicio a más de 2 días solo se ofrece el pago online', async () => {
    const raiz = await abrir(enDias(3));
    expect(radio(raiz, 'BALNEARIO')).toBeNull();
    expect(raiz.textContent).toContain('Para estas fechas, pagá online');
  });

  it('ordena la información: reserva, recursos, pago y condiciones', async () => {
    const raiz = await abrir(enDias(1));
    const titulos = Array.from(raiz.querySelectorAll('form h2')).map((h) => h.textContent!.trim());
    expect(titulos).toEqual(['Tu reserva', 'Recursos', '¿Cómo querés pagar?', 'Condiciones']);

    const datos = Array.from(raiz.querySelectorAll('.datos dt')).map((d) => d.textContent!.trim());
    expect(datos).toEqual(['Entrada', 'Salida', 'Duración', 'Modalidad']);
    expect(raiz.querySelector('.datos')!.textContent).toContain('1 día');
  });

  it('el vencimiento por no presentarse solo se avisa al pagar en el balneario', async () => {
    const raiz = await abrir(enDias(1));
    expect(condiciones(raiz)).not.toContain('Si no te presentás');

    radio(raiz, 'BALNEARIO')!.click();
    fixture.detectChanges();
    expect(condiciones(raiz)).toContain('Si no te presentás a pagar el día de inicio');
  });

  const AVISO =
    'Esta reserva empieza en menos de 48 horas, por lo que no podrá cancelarse desde tu cuenta. Si necesitás cambiarla, consultá en administración.';
  const PROMESA =
    'Podés cancelarla hasta 48 horas antes de la entrada. Si ya la pagaste, se solicita desde Mis reservas y la revisa administración.';

  it.each([
    ['con más anticipación', '2026-12-11T23:59:59-03:00', true],
    ['justo en el límite', '2026-12-12T00:00:00-03:00', true],
    ['con menos de 48 horas', '2026-12-12T00:00:01-03:00', false],
  ])('cancelación %s', async (_caso, ahora, cancelable) => {
    vi.setSystemTime(new Date(ahora));
    const raiz = await abrir('2026-12-14');
    expect(condiciones(raiz)).toContain(cancelable ? PROMESA : AVISO);
    expect(condiciones(raiz)).not.toContain(cancelable ? AVISO : PROMESA);
    expect(raiz.querySelector('.aviso') === null).toBe(cancelable);
  });

  it('al pagar en el balneario sin plazo para cancelar, el aviso acompaña al del vencimiento', async () => {
    const raiz = await abrir(enDias(2));
    radio(raiz, 'BALNEARIO')!.click();
    fixture.detectChanges();
    expect(condiciones(raiz)).toContain(AVISO);
    expect(condiciones(raiz)).toContain('Si no te presentás a pagar');
    expect(condiciones(raiz)).not.toContain(PROMESA);
  });
});
