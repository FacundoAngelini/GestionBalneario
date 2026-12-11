import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { CobroPosnet } from '../../data-access/cobro-posnet';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { Pedido } from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { CobroEfectivo } from '../../ui/confirmar-cobro-efectivo/confirmar-cobro-efectivo';
import { Reparto } from './reparto';

const pedido = (extra: Partial<Pedido> = {}): Pedido =>
  ({
    publicId: 'p1',
    tipoPedido: 'CARPA',
    estadoPedido: 'CONFIRMADO',
    estadoCocina: 'LISTO',
    pagaAlEntregar: false,
    ubicacion: 'Carpa 12 — Pasillo 3',
    detalles: [],
    ...extra,
  }) as Pedido;

describe('Reparto', () => {
  let marcarEntregado: ReturnType<typeof vi.fn>;
  let cobrar: ReturnType<typeof vi.fn>;
  let posnet: ReturnType<typeof vi.fn>;
  let confirmar: ReturnType<typeof vi.fn>;
  let listos: Pedido[];
  let entregados: Pedido[];

  beforeEach(() => {
    marcarEntregado = vi.fn().mockReturnValue(of(pedido()));
    cobrar = vi.fn().mockResolvedValue(null);
    posnet = vi.fn().mockResolvedValue(null);
    listos = [];
    entregados = [];
    confirmar = vi.fn().mockResolvedValue(true);
    TestBed.configureTestingModule({
      providers: [
        { provide: PedidoService, useValue: { reparto: () => of(listos), entregadosDeHoy: () => of(entregados), marcarEntregado } },
        { provide: ErroresPedido, useValue: { mostrar: vi.fn() } },
        { provide: Dialogos, useValue: { confirmar } },
        { provide: CobroEfectivo, useValue: { cobrar } },
        { provide: CobroPosnet, useValue: { cobrar: posnet } },
      ],
    });
  });

  it('un pedido que paga al entregar sin cobrar no se puede entregar', async () => {
    const reparto = TestBed.createComponent(Reparto).componentInstance as any;
    const porCobrar = pedido({ pagaAlEntregar: true, estadoPedido: 'PENDIENTE_PAGO' });
    expect(reparto.debeCobrarse(porCobrar)).toBe(true);
    await reparto.entregar(porCobrar);
    expect(marcarEntregado).not.toHaveBeenCalled();
  });

  it('entrega un pedido ya cobrado tras confirmar', async () => {
    const reparto = TestBed.createComponent(Reparto).componentInstance as any;
    await reparto.entregar(pedido({ pagaAlEntregar: true }));
    expect(marcarEntregado).toHaveBeenCalledWith('p1');
  });

  it('guarda el ticket del cobro', async () => {
    const ticket = { ticketPublicId: 't1' };
    cobrar.mockResolvedValue(ticket);
    const reparto = TestBed.createComponent(Reparto).componentInstance as any;
    await reparto.cobrar(pedido({ pagaAlEntregar: true, estadoPedido: 'PENDIENTE_PAGO' }), 'EFECTIVO');
    expect(reparto.ticket()).toBe(ticket);
    expect(reparto.filtro()).toBe('PARA_ENTREGAR');
    expect(posnet).not.toHaveBeenCalled();
  });

  it('cobra con posnet', async () => {
    const reparto = TestBed.createComponent(Reparto).componentInstance as any;
    await reparto.cobrar(pedido({ pagaAlEntregar: true, estadoPedido: 'PENDIENTE_PAGO' }), 'MERCADO_PAGO');
    expect(posnet).toHaveBeenCalled();
    expect(cobrar).not.toHaveBeenCalled();
  });

  it('separa por cobrar, para entregar y entregados, y busca por lugar', () => {
    const base = { fechaPedido: '2026-12-10', fechaCreacion: '2026-12-10T14:00:00', total: 5000 };
    listos = [
      pedido({ ...base, publicId: 'cobrar', pagaAlEntregar: true, estadoPedido: 'PENDIENTE_PAGO' }),
      pedido({ ...base, publicId: 'pago12' }),
      pedido({ ...base, publicId: 'pago4', tipoPedido: 'SOMBRILLA', ubicacion: 'Sombrilla 4' }),
    ];
    entregados = [pedido({ ...base, publicId: 'ent' }), pedido({ ...base, publicId: 'mesa', tipoPedido: 'MESA' })];
    const fixture = TestBed.createComponent(Reparto);
    fixture.detectChanges();
    const reparto = fixture.componentInstance as any;
    const ids = () => reparto.visibles().map((p: Pedido) => p.publicId);
    expect(ids()).toEqual(['cobrar']);
    reparto.filtro.set('PARA_ENTREGAR');
    expect(ids()).toEqual(['pago12', 'pago4']);
    reparto.busqueda.set('sombrilla 4');
    expect(ids()).toEqual(['pago4']);
    reparto.busqueda.set('');
    reparto.filtro.set('ENTREGADOS');
    expect(ids()).toEqual(['ent']);
  });
});
