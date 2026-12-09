import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { environment } from '../../../core/environments/environment';
import { DevolucionCliente } from '../../../pagos/data-access/pago-a-devolver-model';
import { Reserva } from '../../data-access/reserva-model';
import { MisReservas } from './mis-reservas';

const CLIENTE = 'cli-1';
const URL_RESERVAS = `${environment.apiUrl}/reservas`;
const URL_DEVOLUCIONES = `${environment.apiUrl}/pagos/a-devolver/mios`;

const reserva = (publicId: string): Reserva => ({
  publicId,
  clientePublicId: CLIENTE,
  modalidad: 'DIA',
  montoTotal: 15000,
  fechaInicio: '2026-12-01',
  fechaFin: '2026-12-01',
  recursosPublicIds: [],
  estadoReserva: 'CANCELADA',
  recursosDetalle: [{ publicId: 'r1', nombre: 'Carpa 12', tipo: null }],
  clienteNombre: 'Ana',
  clienteDni: 1,
});

const devolucion = (cambios: Partial<DevolucionCliente>): DevolucionCliente => ({
  origen: 'RESERVA',
  origenPublicId: 'res-1',
  motivo: 'PAGO_TARDIO',
  estado: 'PENDIENTE',
  monto: 15000,
  moneda: 'ARS',
  metodoPago: 'MERCADO_PAGO',
  online: true,
  fechaRegistro: '2026-12-01T10:00:00',
  fechaDevolucion: null,
  montoDevuelto: null,
  ...cambios,
});

describe('MisReservas', () => {
  let fixture: ComponentFixture<MisReservas>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MisReservas],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthClient, useValue: { publicId: signal(CLIENTE) } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(MisReservas);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  /** Responde las dos cargas y muestra el historial (las reservas de prueba están canceladas). */
  async function cargar(devoluciones: DevolucionCliente[] | 'error') {
    fixture.detectChanges();
    const reqDev = http.expectOne(URL_DEVOLUCIONES);
    if (devoluciones === 'error') {
      reqDev.flush('falla', { status: 500, statusText: 'Error' });
    } else {
      reqDev.flush(devoluciones);
    }
    http.expectOne((r) => r.url === URL_RESERVAS).flush([reserva('res-1'), reserva('res-2')]);
    fixture.detectChanges();
    const historial = [...fixture.nativeElement.querySelectorAll('button')].find((b: HTMLElement) =>
      b.textContent?.includes('Historial'),
    ) as HTMLButtonElement | undefined;
    historial?.click();
    fixture.detectChanges();
    await fixture.whenStable();
  }

  const tarjetas = (): HTMLElement[] => [...fixture.nativeElement.querySelectorAll('li.reserva')];

  it('muestra la devolución pendiente en la tarjeta de su reserva', async () => {
    await cargar([devolucion({})]);

    const [primera, segunda] = tarjetas();
    const linea = primera.querySelector('.devolucion');
    expect(linea?.textContent).toContain('Devolución en proceso');
    expect(linea?.textContent).toContain('por Mercado Pago');
    expect(linea?.textContent).toContain('El pago llegó fuera de plazo');
    expect(linea?.classList).not.toContain('devolucion--hecha');
    expect(segunda.querySelector('.devolucion')).toBeNull();
  });

  it('muestra la devolución hecha con monto, fecha y medio', async () => {
    await cargar([
      devolucion({ estado: 'DEVUELTO', online: false, metodoPago: 'EFECTIVO', fechaDevolucion: '2026-12-08', montoDevuelto: 5000 }),
    ]);

    const linea = tarjetas()[0].querySelector('.devolucion');
    expect(linea?.classList).toContain('devolucion--hecha');
    expect(linea?.textContent).toContain('Te devolvimos');
    expect(linea?.textContent).toContain('5.000');
    expect(linea?.textContent).toMatch(/8.*dic.*2026/);
    expect(linea?.textContent).toContain('en el balneario');
    expect(linea?.querySelector('mat-icon')?.textContent).toContain('task_alt');
  });

  it('ignora las devoluciones de pedidos (todavía no hay pantalla de pedidos del cliente)', async () => {
    await cargar([devolucion({ origen: 'PEDIDO', origenPublicId: 'res-1' })]);
    expect(fixture.nativeElement.querySelector('.devolucion')).toBeNull();
  });

  it('si fallan las devoluciones, las reservas se muestran igual', async () => {
    await cargar('error');
    expect(tarjetas().length).toBe(2);
    expect(fixture.nativeElement.querySelector('.devolucion')).toBeNull();
  });
});
