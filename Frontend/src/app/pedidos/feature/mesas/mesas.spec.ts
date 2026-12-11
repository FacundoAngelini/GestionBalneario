import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ProductoService } from '../../../productos/data-access/producto-service';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { CobroPedidoService } from '../../data-access/cobro-pedido-service';
import { CobroPosnet } from '../../data-access/cobro-posnet';
import { CuentaMesaService } from '../../data-access/cuenta-mesa-service';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { EstadoCocina } from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { CobroEfectivo } from '../../ui/confirmar-cobro-efectivo/confirmar-cobro-efectivo';
import { Mesas } from './mesas';

const linea = (nombre: string, estadoCocina: EstadoCocina) => ({
  publicId: nombre,
  cantidad: 2,
  precio: 1000,
  producto: { nombre },
  estadoCocina,
});
const MESA = {
  publicId: 'm5',
  tipoPedido: 'MESA',
  ubicacion: 'Mesa 5',
  fechaPedido: '2026-12-10',
  fechaCreacion: '2026-12-10T14:00:00',
  estadoPedido: 'PENDIENTE_PAGO',
  detalles: [linea('Milanesa', 'ENTREGADO'), linea('Agua', 'LISTO'), linea('Flan', 'PENDIENTE')],
};
const CUENTA = { publicId: 'c5', ubicacion: 'Mesa 5', total: 4000, cuentaCerrada: true, detalles: [] };
const TICKET = { pedidoPublicId: 'c5', ticketPublicId: 't1', lineas: [], total: 4000 };

describe('Mesas', () => {
  let posnet: ReturnType<typeof vi.fn>;
  let efectivo: ReturnType<typeof vi.fn>;
  let cotizar: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    posnet = vi.fn().mockResolvedValue(TICKET);
    efectivo = vi.fn().mockResolvedValue(TICKET);
    cotizar = vi.fn().mockReturnValue(of({ subtotal: 4000, descuentoPorcentaje: 10, descuentoMonto: 400, total: 3600 }));
    TestBed.configureTestingModule({
      providers: [
        { provide: CuentaMesaService, useValue: { listarEstados: () => of([]), cuentaAbierta: () => of(CUENTA) } },
        {
          provide: PedidoService,
          useValue: {
            pedidosMesaListos: () => of([MESA]),
            entregadosDeHoy: () => of([MESA, { ...MESA, publicId: 'c1', tipoPedido: 'CARPA', ubicacion: 'Carpa 1' }]),
          },
        },
        { provide: ProductoService, useValue: { listar: () => of([]) } },
        { provide: CobroPedidoService, useValue: { cotizarEfectivo: cotizar } },
        { provide: CobroPosnet, useValue: { cobrar: posnet } },
        { provide: CobroEfectivo, useValue: { cobrar: efectivo } },
        { provide: ErroresPedido, useValue: { mostrar: vi.fn() } },
        { provide: Dialogos, useValue: { confirmar: vi.fn() } },
      ],
    });
  });

  const crear = () => {
    const fixture = TestBed.createComponent(Mesas);
    fixture.detectChanges();
    const mesas = fixture.componentInstance as any;
    return { fixture, mesas };
  };

  const productos = (fixture: { nativeElement: HTMLElement }) =>
    [...fixture.nativeElement.querySelectorAll('.tarjeta__lineas span')].map((e) => e.textContent);

  it('si fallan los productos ofrece reintentar, sin salir de la cuenta', () => {
    const listar = vi.fn().mockReturnValueOnce(throwError(() => new Error())).mockReturnValue(of([]));
    TestBed.overrideProvider(ProductoService, { useValue: { listar } });
    const { fixture, mesas } = crear();
    mesas.mesaActual.set({ numero: 5 });
    mesas.cuentaActual.set({ ...CUENTA, cuentaCerrada: false });
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    const alerta = raiz.querySelector('.cuenta [role="alert"]')!;
    expect(alerta.textContent).toContain('No se pudo cargar el catálogo de productos');
    (alerta.querySelector('button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(listar).toHaveBeenCalledTimes(2);
    expect(raiz.querySelector('.cuenta [role="alert"]')).toBeNull();
    expect(raiz.querySelector('app-selector-productos')).not.toBeNull();
  });

  it('en los listos muestra solo los productos para llevar', () => {
    const { fixture } = crear();
    expect(productos(fixture)).toEqual(['Agua']);
  });

  it('los entregados muestran solo mesas y lo que ya se llevó', () => {
    const { fixture, mesas } = crear();
    mesas.vistaPedidos.set('ENTREGADOS');
    fixture.detectChanges();
    expect(productos(fixture)).toEqual(['Milanesa']);
    expect(fixture.nativeElement.textContent).not.toContain('Carpa 1');
  });

  it('cobra con el medio elegido y deja el ticket', async () => {
    const { mesas } = crear();
    mesas.cuentaActual.set(CUENTA);
    await mesas.cobrar('MERCADO_PAGO');
    expect(posnet).toHaveBeenCalledWith(CUENTA);
    expect(efectivo).not.toHaveBeenCalled();
    expect(mesas.ticket()).toBe(TICKET);
    expect(mesas.cuentaActual()).toBeNull();
  });

  async function abrirCuenta(cuentaCerrada: boolean) {
    const { fixture, mesas } = crear();
    mesas.mesaActual.set({ numero: 5 });
    mesas.cuentaActual.set({ ...CUENTA, cuentaCerrada });
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const linea = () =>
      (fixture.nativeElement as HTMLElement).querySelector('.cuenta__efectivo')?.textContent?.replace(/\s+/g, ' ') ?? null;
    return { fixture, mesas, linea };
  }

  it('con la cuenta cerrada muestra el total y lo que se paga en efectivo', async () => {
    const { fixture, linea } = await abrirCuenta(true);
    expect(cotizar).toHaveBeenCalledWith('c5');
    expect(linea()).toContain('Pagando en efectivo:');
    expect(linea()).toContain('3.600,00 (10 % de descuento)');
    expect(fixture.nativeElement.querySelector('.resumen__total').textContent).toContain('4.000,00');
  });

  it('con la cuenta abierta no cotiza, y al reabrirla quita la línea', async () => {
    const abierta = await abrirCuenta(false);
    expect(cotizar).not.toHaveBeenCalled();
    expect(abierta.linea()).toBeNull();

    const cerrada = await abrirCuenta(true);
    expect(cerrada.linea()).not.toBeNull();
    cerrada.mesas.cuentaActual.set({ ...CUENTA, cuentaCerrada: false });
    cerrada.fixture.detectChanges();
    expect(cerrada.linea()).toBeNull();
  });

  it('sin descuento no muestra la línea de efectivo', async () => {
    cotizar.mockReturnValue(of({ subtotal: 4000, descuentoPorcentaje: 0, descuentoMonto: 0, total: 4000 }));
    const { linea } = await abrirCuenta(true);
    expect(linea()).toBeNull();
  });

  it('si falla la cotización no muestra la línea y se puede cobrar igual', async () => {
    cotizar.mockReturnValue(throwError(() => new Error('falla')));
    const { mesas, linea } = await abrirCuenta(true);
    expect(linea()).toBeNull();
    await mesas.cobrar('EFECTIVO');
    expect(efectivo).toHaveBeenCalled();
  });

  it('no cobra con la cuenta abierta', async () => {
    const { mesas } = crear();
    mesas.cuentaActual.set({ ...CUENTA, cuentaCerrada: false });
    await mesas.cobrar('EFECTIVO');
    expect(efectivo).not.toHaveBeenCalled();
  });

  it('si no se cobró, sigue en la cuenta', async () => {
    posnet.mockResolvedValue(null);
    const { mesas } = crear();
    mesas.mesaActual.set({ numero: 5 });
    mesas.cuentaActual.set(CUENTA);
    await mesas.cobrar('MERCADO_PAGO');
    expect(mesas.ticket()).toBeNull();
    expect(mesas.cuentaActual()).toEqual(CUENTA);
  });
});
