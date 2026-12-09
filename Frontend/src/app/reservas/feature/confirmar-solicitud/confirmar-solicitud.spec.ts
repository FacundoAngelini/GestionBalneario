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
import { ConfirmarSolicitud, irAMercadoPago, limitePagoEnBalneario } from './confirmar-solicitud';

const URL_RESERVAS = `${environment.apiUrl}/reservas`;

function enDias(n: number): string {
  const hoy = new Date();
  return aIso(new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + n));
}

const recurso = { publicId: 'recurso-1', nombre: 'Carpa 1', tipo: 'CARPA', sectorNombre: 'Norte', precios: [] } as unknown as RecursoCatalogo;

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

  beforeEach(() => {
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
    http.verify();
    vi.restoreAllMocks();
  });

  it('el límite para pagar en el balneario es hoy más 2 días', () => {
    expect(limitePagoEnBalneario(new Date(2026, 11, 30))).toBe('2027-01-01');
  });

  it('por defecto se paga online y redirige a Mercado Pago', async () => {
    const abrirMp = vi.spyOn(irAMercadoPago, 'abrir').mockImplementation(() => undefined);
    const raiz = await abrir(enDias(1));
    expect(radio(raiz, 'ONLINE')!.checked).toBe(true);

    enviar(raiz);
    const req = http.expectOne(`${URL_RESERVAS}/checkout-online`);
    expect(req.request.body).toMatchObject({ clientePublicId: 'cliente-1', recursosPublicIds: ['recurso-1'] });
    req.flush({ reservaPublicId: 'r1', pagoPublicId: 'p1', urlMercadoPago: 'https://mp.test/pagar', montoTotal: 1000, mensaje: '' });
    await fixture.whenStable();

    expect(abrirMp).toHaveBeenCalledWith('https://mp.test/pagar');
    expect(seleccion.elegidos()).toEqual([]);
  });

  it('con inicio dentro de 2 días se puede elegir pagar en el balneario', async () => {
    const raiz = await abrir(enDias(2));
    const balneario = radio(raiz, 'BALNEARIO')!;
    balneario.click();
    fixture.detectChanges();

    enviar(raiz);
    const req = http.expectOne(`${URL_RESERVAS}/sin-pago`);
    req.flush({ publicId: 'r1', estadoReserva: 'PENDIENTE', modalidad: 'DIA', fechaInicio: enDias(2), fechaFin: enDias(2), montoTotal: 1000 });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(raiz.textContent).toContain('¡Reserva registrada!');
  });

  it('con inicio a más de 2 días solo se ofrece el pago online', async () => {
    const raiz = await abrir(enDias(3));
    expect(radio(raiz, 'BALNEARIO')).toBeNull();
    expect(raiz.textContent).toContain('Para estas fechas, pagá online');
  });
});
