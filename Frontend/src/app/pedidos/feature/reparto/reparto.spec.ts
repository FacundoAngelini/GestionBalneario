import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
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
  let confirmar: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    marcarEntregado = vi.fn().mockReturnValue(of(pedido()));
    cobrar = vi.fn().mockResolvedValue(null);
    confirmar = vi.fn().mockResolvedValue(true);
    TestBed.configureTestingModule({
      providers: [
        { provide: PedidoService, useValue: { reparto: () => of([]), marcarEntregado } },
        { provide: ErroresPedido, useValue: { mostrar: vi.fn() } },
        { provide: Dialogos, useValue: { confirmar } },
        { provide: CobroEfectivo, useValue: { cobrar } },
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
    await reparto.cobrar(pedido({ pagaAlEntregar: true, estadoPedido: 'PENDIENTE_PAGO' }));
    expect(reparto.ticket()).toBe(ticket);
  });
});
