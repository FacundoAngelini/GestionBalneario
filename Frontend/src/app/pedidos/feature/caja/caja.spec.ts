import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { CobroPedidoService } from '../../data-access/cobro-pedido-service';
import { CobroPosnet } from '../../data-access/cobro-posnet';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { Pedido } from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { CobroEfectivo } from '../../ui/confirmar-cobro-efectivo/confirmar-cobro-efectivo';
import { Caja } from './caja';

const pedido = (extra: Partial<Pedido> = {}): Pedido =>
  ({
    publicId: 'p1',
    fechaPedido: '2026-01-10',
    fechaCreacion: '2026-01-10T10:00:00',
    tipoPedido: 'CARPA',
    estadoPedido: 'PENDIENTE_PAGO',
    estadoCocina: 'PENDIENTE',
    cuentaCerrada: false,
    pagaAlEntregar: false,
    ubicacion: 'Carpa 1 — Pasillo 2',
    detalles: [],
    ...extra,
  }) as Pedido;

describe('Caja', () => {
  let listar: ReturnType<typeof vi.fn>;
  let cancelar: ReturnType<typeof vi.fn>;
  let cancelarPagado: ReturnType<typeof vi.fn>;
  let confirmar: ReturnType<typeof vi.fn>;
  let cobrar: ReturnType<typeof vi.fn>;
  let posnet: ReturnType<typeof vi.fn>;
  let avisar: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    listar = vi.fn().mockReturnValue(of([]));
    cancelar = vi.fn().mockReturnValue(of(pedido()));
    cancelarPagado = vi.fn().mockReturnValue(of(pedido()));
    confirmar = vi.fn().mockResolvedValue(true);
    cobrar = vi.fn().mockResolvedValue(null);
    posnet = vi.fn().mockResolvedValue(null);
    avisar = vi.fn();
    TestBed.configureTestingModule({
      providers: [
        { provide: PedidoService, useValue: { listar, cancelar, cancelarPagado } },
        { provide: CobroPedidoService, useValue: { ticket: () => of({ ticketPublicId: 't1' }) } },
        { provide: ErroresPedido, useValue: { mostrar: vi.fn() } },
        { provide: Dialogos, useValue: { confirmar, avisar } },
        { provide: CobroEfectivo, useValue: { cobrar } },
        { provide: CobroPosnet, useValue: { cobrar: posnet } },
        provideRouter([]),
      ],
    });
  });

  const crear = () => TestBed.createComponent(Caja).componentInstance as any;

  it('decide qué acciones ofrece según estado y lugar', () => {
    const caja = crear();
    const mesaAbierta = pedido({ tipoPedido: 'MESA', ubicacion: 'Mesa 3' });
    expect(caja.puedeCobrar(mesaAbierta)).toBe(false);
    expect(caja.puedeCancelar(mesaAbierta)).toBe(false);
    expect(caja.puedeCobrar(pedido({ tipoPedido: 'MESA', cuentaCerrada: true }))).toBe(true);
    expect(caja.puedeCobrar(pedido())).toBe(true);
    const pagado = pedido({ estadoPedido: 'CONFIRMADO' });
    expect(caja.puedeCobrar(pagado)).toBe(false);
    expect(caja.puedeCancelarPagado(pagado)).toBe(true);
    expect(caja.tieneTicket(pagado)).toBe(true);
    expect(caja.tieneTicket(pedido())).toBe(false);
  });

  it('cancelar pide confirmación y no cancela si se rechaza', async () => {
    const caja = crear();
    confirmar.mockResolvedValue(false);
    await caja.cancelar(pedido());
    expect(cancelar).not.toHaveBeenCalled();
    confirmar.mockResolvedValue(true);
    await caja.cancelar(pedido());
    expect(cancelar).toHaveBeenCalledWith('p1');
  });

  it('cancelar un pedido pagado exige un motivo válido', async () => {
    const caja = crear();
    const pagado = pedido({ estadoPedido: 'CONFIRMADO' });
    caja.motivo.set('no');
    await caja.cancelarPagado(pagado);
    expect(cancelarPagado).not.toHaveBeenCalled();
    caja.motivo.set('  El cliente se fue  ');
    await caja.cancelarPagado(pagado);
    expect(cancelarPagado).toHaveBeenCalledWith('p1', 'El cliente se fue');
  });

  it('guarda el ticket del cobro y vuelve a habilitar los botones', async () => {
    const ticket = { ticketPublicId: 't1' };
    cobrar.mockResolvedValue(ticket);
    const caja = crear();
    await caja.cobrar(pedido(), 'EFECTIVO');
    expect(posnet).not.toHaveBeenCalled();
    expect(caja.ticket()).toBe(ticket);
    expect(caja.procesando()).toBeNull();
  });

  it('no cobra dos veces mientras hay una acción en curso', async () => {
    const caja = crear();
    caja.procesando.set('otro');
    await caja.cobrar(pedido(), 'EFECTIVO');
    await caja.cobrar(pedido(), 'MERCADO_PAGO');
    expect(cobrar).not.toHaveBeenCalled();
    expect(posnet).not.toHaveBeenCalled();
  });

  it('cobra con posnet', async () => {
    await crear().cobrar(pedido(), 'MERCADO_PAGO');
    expect(posnet).toHaveBeenCalled();
    expect(cobrar).not.toHaveBeenCalled();
  });

  it('al cargar un pedido que paga al entregar sube la página antes de avisar', async () => {
    const orden: string[] = [];
    const subir = vi.spyOn(window, 'scrollTo').mockImplementation(() => void orden.push('subir'));
    avisar.mockImplementation(async () => void orden.push('avisar'));
    const caja = crear();
    caja.vista.set('nuevo');
    await caja.pedidoCreado({ pedido: pedido(), ticket: null });
    expect(caja.vista()).toBe('lista');
    expect(orden).toEqual(['subir', 'avisar']);
    subir.mockRestore();
  });

  it('elegir una fecha en el calendario filtra por ese día', () => {
    const fixture = TestBed.createComponent(Caja);
    fixture.detectChanges();
    const caja = fixture.componentInstance as any;
    caja.elegirFecha(new Date(2026, 0, 9));
    fixture.detectChanges();
    expect(caja.filtroFecha()).toBe('2026-01-09');
    expect(listar).toHaveBeenLastCalledWith({ fecha: '2026-01-09' });
    caja.limpiarFiltros();
    expect(caja.fechaElegida()).toBeNull();
  });

  it('el calendario no deja elegir días futuros', () => {
    const fixture = TestBed.createComponent(Caja);
    fixture.detectChanges();
    const campo: HTMLInputElement = fixture.nativeElement.querySelector('#filtro-fecha');
    const hoy = new Date();
    const dos = (n: number) => String(n).padStart(2, '0');
    expect(campo.getAttribute('max')).toContain(`${hoy.getFullYear()}-${dos(hoy.getMonth() + 1)}-${dos(hoy.getDate())}`);
  });

  it('busca por lugar dentro de la lista', () => {
    const caja = crear();
    caja.pedidos.datos = signal([pedido({ publicId: 'a' }), pedido({ publicId: 'b', ubicacion: 'Carpa 7 — Pasillo 1' })]);
    caja.filtroFecha.set('');
    caja.busqueda.set('carpa 7');
    expect(caja.visibles().map((p: Pedido) => p.publicId)).toEqual(['b']);
  });

  it('muestra solo lo que coincide con los filtros, el más nuevo primero', () => {
    const caja = crear();
    caja.pedidos.datos = signal([
      pedido({ publicId: 'a', fechaCreacion: '2026-01-10T09:00:00' }),
      pedido({ publicId: 'b', fechaCreacion: '2026-01-10T11:00:00' }),
      pedido({ publicId: 'c', tipoPedido: 'MESA' }),
      pedido({ publicId: 'd', fechaPedido: '2026-01-09' }),
    ]);
    caja.filtroFecha.set('2026-01-10');
    caja.filtroTipo.set('CARPA');
    expect(caja.visibles().map((p: Pedido) => p.publicId)).toEqual(['b', 'a']);
  });
});
