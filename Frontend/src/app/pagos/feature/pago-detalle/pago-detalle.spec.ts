import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ROLES } from '../../../auth/data-access/roles.constants';
import { environment } from '../../../core/environments/environment';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { PagoADevolver } from '../../data-access/pago-a-devolver-model';
import { PagoDetalle as Detalle } from '../../data-access/pago-model';
import { PagoDetalle } from './pago-detalle';

const URL = `${environment.apiUrl}/pagos/pago-1/detalle`;

const devolucion = (cambios: Partial<PagoADevolver> = {}): PagoADevolver => ({
  publicId: 'dev-1',
  estado: 'PENDIENTE',
  motivo: 'COBRO_RESERVA_ANULADO',
  detalle: null,
  monto: 30000,
  moneda: 'ARS',
  metodoPago: 'EFECTIVO',
  paymentIdMp: null,
  fechaRegistro: '2026-12-08T10:00:00',
  origen: 'RESERVA',
  origenPublicId: 'abcdef12-0000-0000-0000-000000000000',
  clienteNombre: 'Ana Paz',
  clienteEmail: null,
  devolucion: null,
  ...cambios,
});

const detalleReserva = (cambios: Partial<Detalle> = {}): Detalle => ({
  resumen: {
    publicId: 'pago-1',
    tipo: 'RESERVA',
    monto: 30000,
    descuento: 0,
    metodoPago: 'EFECTIVO',
    estadoPago: 'PAGADO',
    fechaPago: '2026-12-08',
    origenPublicId: 'abcdef12-0000-0000-0000-000000000000',
    clienteNombre: 'Ana Paz',
    cobradoPor: 'cajero1',
    estadoDevolucion: 'PENDIENTE',
  },
  paymentIdMp: null,
  clienteEmail: 'ana@ejemplo.test',
  reserva: {
    publicId: 'abcdef12-0000-0000-0000-000000000000',
    estado: 'CANCELADA',
    fechaInicio: '2026-12-20',
    fechaFin: '2026-12-21',
    montoTotal: 30000,
    recursos: ['Carpa 7'],
  },
  pedido: null,
  devoluciones: [devolucion()],
  ...cambios,
});

describe('PagoDetalle', () => {
  let fixture: ComponentFixture<PagoDetalle>;
  let http: HttpTestingController;

  const crear = async (roles: string[], detalle: Detalle) => {
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: false, media: query, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {} }));
    await TestBed.configureTestingModule({
      imports: [PagoDetalle],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ publicId: 'pago-1' }) } } },
        { provide: AuthClient, useValue: { tieneAlgunRol: (g: readonly string[]) => g.some((r) => roles.includes(r)) } },
        { provide: Dialogos, useValue: { avisar: vi.fn().mockResolvedValue(undefined) } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(PagoDetalle);
    http = TestBed.inject(HttpTestingController);
    http.expectOne(URL).flush(detalle);
    fixture.detectChanges();
    await fixture.whenStable();
  };

  const texto = (): string => fixture.nativeElement.textContent as string;
  const boton = (t: string): HTMLButtonElement | undefined =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button')).find((b) =>
      b.textContent?.includes(t),
    );

  afterEach(() => {
    http?.verify();
    vi.unstubAllGlobals();
  });

  it('muestra el cobro, la reserva con su vínculo y el pago a devolver', async () => {
    await crear([ROLES.GERENTE], detalleReserva());
    expect(texto()).toContain('Pago de reserva');
    expect(texto()).toContain('ana@ejemplo.test');
    expect(texto()).toContain('Reserva ABCDEF12');
    expect(texto()).toContain('Carpa 7');
    expect(texto()).toContain('Cobro de reserva anulado');
    const enlace = (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>('a[href*="buscar="]');
    expect(enlace?.getAttribute('href')).toBe('/reservas/gestion?buscar=abcdef12');
  });

  it('el gerente abre el formulario y al registrar vuelve a pedir el pago', async () => {
    await crear([ROLES.GERENTE], detalleReserva());
    boton('Registrar devolución')!.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('app-formulario-devolucion')).not.toBeNull();

    const textarea = (fixture.nativeElement as HTMLElement).querySelector<HTMLTextAreaElement>('textarea')!;
    textarea.value = 'Devuelto en caja';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    boton('Confirmar devolución')!.click();

    http.expectOne(`${environment.apiUrl}/pagos/a-devolver/dev-1/devolucion`).flush(devolucion({ estado: 'DEVUELTO' }));
    http.expectOne(URL).flush(detalleReserva());
  });

  it('administración ve el estado de la devolución pero no puede registrarla', async () => {
    await crear([ROLES.ADMINISTRACION], detalleReserva({ clienteEmail: null }));
    expect(boton('Registrar devolución')).toBeUndefined();
    expect(texto()).toContain('La devolución la registra un gerente o el administrador.');
    expect(texto()).toContain('Ver la reserva en Gestión de reservas');
  });

  it('un pago de pedido muestra su lugar y estados, sin vínculo', async () => {
    await crear(
      [ROLES.CAJERO],
      detalleReserva({
        resumen: { ...detalleReserva().resumen, tipo: 'PEDIDO', cobradoPor: null, estadoDevolucion: 'NINGUNA' },
        reserva: null,
        pedido: {
          publicId: '12345678-0000-0000-0000-000000000000',
          tipoPedido: 'MESA',
          lugar: 'Mesa 5',
          estadoPedido: 'ENTREGADO',
          estadoCocina: 'ENTREGADO',
          fechaCreacion: '2026-12-08T13:00:00',
        },
        devoluciones: [],
        clienteEmail: null,
      }),
    );
    expect(texto()).toContain('Pedido 12345678');
    expect(texto()).toContain('Mesa · Mesa 5');
    expect(texto()).toContain('Este pago no tiene pagos a devolver.');
    expect((fixture.nativeElement as HTMLElement).querySelector('a[href*="buscar="]')).toBeNull();
  });
});
