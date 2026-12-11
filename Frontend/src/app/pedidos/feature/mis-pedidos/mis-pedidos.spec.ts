import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { environment } from '../../../core/environments/environment';
import { DevolucionCliente } from '../../../pagos/data-access/pago-a-devolver-model';
import { Reserva } from '../../../reservas/data-access/reserva-model';
import { irAMercadoPago } from '../../../reservas/feature/confirmar-solicitud/confirmar-solicitud';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { Pedido } from '../../data-access/pedido-model';
import { MisPedidos } from './mis-pedidos';
import { HOY, pedidoDePrueba } from './pedido-de-prueba';

const API = environment.apiUrl;
const URL_MIOS = `${API}/pedidos/mios`;
const URL_PRODUCTOS = `${API}/productos/disponibles`;
const URL_RESERVAS = `${API}/reservas`;
const URL_DEVOLUCIONES = `${API}/pagos/a-devolver/mios`;
const ID = pedidoDePrueba().publicId;

const reservaConfirmadaDeHoy: Reserva = {
  publicId: 'res-1',
  clientePublicId: 'cli-1',
  modalidad: 'DIA',
  montoTotal: 1000,
  fechaInicio: HOY,
  fechaFin: HOY,
  recursosPublicIds: [],
  estadoReserva: 'CONFIRMADA',
  recursosDetalle: [{ publicId: 'c12', nombre: 'Carpa 12', tipo: 'CARPA' }],
  clienteNombre: 'Ana',
  clienteDni: 1,
};

describe('MisPedidos', () => {
  let fixture: ComponentFixture<MisPedidos>;
  let http: HttpTestingController;
  let raiz: HTMLElement;
  const confirmar = vi.fn();
  const mostrar = vi.fn().mockResolvedValue(undefined);
  const open = vi.fn();

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(`${HOY}T12:05:00`));
    confirmar.mockReset();
    mostrar.mockClear();
    open.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthClient, useValue: { publicId: signal('cli-1') } },
        { provide: Dialogos, useValue: { confirmar } },
        { provide: ErroresPedido, useValue: { mostrar } },
        { provide: MatSnackBar, useValue: { open } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  /** Abre la pantalla y responde las cargas iniciales. */
  function abrir(pedidos: Pedido[], opciones: { reservas?: Reserva[]; devoluciones?: DevolucionCliente[] } = {}) {
    fixture = TestBed.createComponent(MisPedidos);
    raiz = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne(URL_PRODUCTOS).flush([]);
    http.expectOne((r) => r.url === URL_RESERVAS && r.params.get('clientePublicId') === 'cli-1').flush(opciones.reservas ?? []);
    http.expectOne(URL_DEVOLUCIONES).flush(opciones.devoluciones ?? []);
    http.expectOne(URL_MIOS).flush(pedidos);
    fixture.detectChanges();
    fixture.detectChanges();
  }

  const botonCon = (texto: string) =>
    [...raiz.querySelectorAll('button')].find((b) => b.textContent?.includes(texto)) as HTMLButtonElement | undefined;

  /** Pasa a "Mis pedidos"; esa pestaña vuelve a consultar y se responde con `pedidos`. */
  function verMisPedidos(pedidos: Pedido[] = []) {
    botonCon('Mis pedidos')!.click();
    fixture.detectChanges();
    http.match(URL_MIOS).forEach((r) => r.flush(pedidos));
    fixture.detectChanges();
  }

  it('consulta solo sus pedidos (/pedidos/mios) y, sin pedidos, ofrece pedir', () => {
    abrir([]);
    http.expectNone(`${API}/pedidos`);
    expect(raiz.querySelector('app-nuevo-pedido')).not.toBeNull();
    verMisPedidos();
    expect(raiz.textContent).toContain('Todavía no hiciste pedidos');
  });

  it('sin una reserva confirmada de hoy avisa en "Pedir"; con ella, no', () => {
    abrir([]);
    expect(raiz.textContent).toContain('necesitás una reserva');
    fixture.destroy();
    abrir([], { reservas: [reservaConfirmadaDeHoy] });
    expect(raiz.textContent).not.toContain('necesitás una reserva');
  });

  it('mientras consulta las reservas, o si fallan, no dice que falta una reserva', () => {
    fixture = TestBed.createComponent(MisPedidos);
    raiz = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne(URL_PRODUCTOS).flush([]);
    http.expectOne(URL_DEVOLUCIONES).flush([]);
    http.expectOne(URL_MIOS).flush([]);
    fixture.detectChanges();
    expect(raiz.textContent).toContain('Consultando tus reservas…');
    expect(raiz.textContent).not.toContain('necesitás una reserva');

    http.expectOne((r) => r.url === URL_RESERVAS).flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(raiz.textContent).toContain('No pudimos consultar tus reservas');
    expect(raiz.textContent).not.toContain('necesitás una reserva');

    botonCon('Reintentar')!.click();
    fixture.detectChanges();
    expect(raiz.textContent).toContain('Consultando tus reservas…');
    http.expectOne((r) => r.url === URL_RESERVAS).flush([reservaConfirmadaDeHoy]);
    fixture.detectChanges();
    expect(raiz.textContent).not.toContain('Consultando tus reservas');
    expect(botonCon('Reintentar')).toBeUndefined();
  });

  it('con un pedido sin pagar abre "Mis pedidos" con la cuenta regresiva, que avanza cada segundo', () => {
    abrir([pedidoDePrueba()]);
    expect(raiz.textContent).toContain('En curso');
    expect(raiz.textContent).toContain('Te quedan 5:00');
    vi.advanceTimersByTime(1000);
    fixture.detectChanges();
    expect(raiz.textContent).toContain('Te quedan 4:59');
    // Sin pagar no muestra el estado de cocina
    expect(raiz.textContent).not.toContain('En espera');
  });

  it('al vencer el plazo oculta pagar y cancelar y vuelve a consultar', () => {
    vi.setSystemTime(new Date(`${HOY}T12:09:58`));
    abrir([pedidoDePrueba()]);
    expect(botonCon('Pagar con Mercado Pago')).toBeDefined();
    vi.advanceTimersByTime(3000);
    fixture.detectChanges();
    http.expectOne(URL_MIOS).flush([pedidoDePrueba({ estadoPedido: 'CANCELADO', vencimientoPago: null, linkPago: null })]);
    fixture.detectChanges();
    expect(botonCon('Pagar con Mercado Pago')).toBeUndefined();
    expect(botonCon('Cancelar pedido')).toBeUndefined();
    expect(raiz.textContent).toContain('Anteriores');
  });

  it('pagar lleva al link de Mercado Pago del pedido', () => {
    const abrirMp = vi.spyOn(irAMercadoPago, 'abrir').mockImplementation(() => undefined);
    abrir([pedidoDePrueba()]);
    botonCon('Pagar con Mercado Pago')!.click();
    expect(abrirMp).toHaveBeenCalledWith('https://mp.test/pagar');
  });

  it('cancelar pide confirmación y, si acepta, cancela y actualiza', async () => {
    confirmar.mockResolvedValue(true);
    abrir([pedidoDePrueba()]);
    botonCon('Cancelar pedido')!.click();
    await vi.waitFor(() => expect(confirmar).toHaveBeenCalled());
    const req = await vi.waitFor(() => http.expectOne(`${API}/pedidos/${ID}/cancelar`));
    expect(req.request.method).toBe('PATCH');
    req.flush(null);
    expect(open).toHaveBeenCalledWith('Pedido cancelado', 'Cerrar', { duration: 5000 });
    fixture.detectChanges();
    http.expectOne(URL_MIOS).flush([]);
  });

  it('si no confirma, no cancela', async () => {
    confirmar.mockResolvedValue(false);
    abrir([pedidoDePrueba()]);
    botonCon('Cancelar pedido')!.click();
    await vi.waitFor(() => expect(confirmar).toHaveBeenCalled());
    await Promise.resolve();
    http.expectNone(`${API}/pedidos/${ID}/cancelar`);
  });

  it('un error al cancelar se muestra y actualiza la lista', async () => {
    confirmar.mockResolvedValue(true);
    abrir([pedidoDePrueba()]);
    botonCon('Cancelar pedido')!.click();
    const req = await vi.waitFor(() => http.expectOne(`${API}/pedidos/${ID}/cancelar`));
    req.flush({ message: 'Los datos son inválidos: No puedes cancelar un pedido que ya fue pagado' }, { status: 400, statusText: 'Bad' });
    expect(mostrar).toHaveBeenCalledWith(expect.objectContaining({ status: 400 }), 'cancelar');
    fixture.detectChanges();
    http.expectOne(URL_MIOS).flush([]);
  });

  it('un pedido pagado muestra el estado de cocina y no ofrece pagar ni cancelar', () => {
    const pagado = pedidoDePrueba({ estadoPedido: 'CONFIRMADO', estadoCocina: 'PREPARANDO', vencimientoPago: null, linkPago: null });
    abrir([pagado]);
    verMisPedidos([pagado]);
    expect(raiz.textContent).toContain('Pagado');
    expect(raiz.textContent).toContain('Preparando');
    expect(botonCon('Cancelar pedido')).toBeUndefined();
  });

  it('muestra la devolución de un pedido', () => {
    const devolucion: DevolucionCliente = {
      origen: 'PEDIDO',
      origenPublicId: ID,
      motivo: 'CANCELACION_PEDIDO_PAGADO',
      estado: 'DEVUELTO',
      monto: 5000,
      moneda: 'ARS',
      metodoPago: 'MERCADO_PAGO',
      online: true,
      fechaRegistro: `${HOY}T12:30:00`,
      fechaDevolucion: HOY,
      montoDevuelto: 5000,
    };
    const cancelado = pedidoDePrueba({ estadoPedido: 'CANCELADO', vencimientoPago: null });
    abrir([cancelado], { devoluciones: [devolucion] });
    verMisPedidos([cancelado]);
    expect(raiz.textContent).toContain('Te devolvimos');
  });
});
