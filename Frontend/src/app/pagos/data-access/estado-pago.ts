import { inject, Service } from '@angular/core';
import { map, Observable } from 'rxjs';
import { PedidoService } from '../../pedidos/data-access/pedido-service';
import { ReservaService } from '../../reservas/data-access/reserva-service';
import {
  ESTADO_PAGO_PEDIDO,
  ESTADO_PAGO_RESERVA,
  OperacionPago,
  TipoOperacionPago,
} from './estado-pago-model';

/**
 * Estado real de una reserva o un pedido pagado por Mercado Pago, consultado con el JWT.
 * El pago lo confirma el webhook (pago PAGADO y reserva/pedido CONFIRMADO en la misma transacción),
 * así que alcanza con el estado de la reserva o el pedido. Nunca se usan los parámetros de la URL de vuelta.
 */
@Service()
export class EstadoPagoService {
  private readonly reservaService = inject(ReservaService);
  private readonly pedidoService = inject(PedidoService);

  consultar(tipo: TipoOperacionPago, publicId: string): Observable<OperacionPago> {
    if (tipo === 'reserva') {
      return this.reservaService.obtener(publicId).pipe(
        map((r) => ({
          tipo,
          publicId: r.publicId,
          estado: ESTADO_PAGO_RESERVA[r.estadoReserva] ?? 'pendiente',
          total: r.montoTotal,
        })),
      );
    }
    return this.pedidoService.obtener(publicId).pipe(
      map((p) => ({
        tipo,
        publicId: p.publicId,
        estado: ESTADO_PAGO_PEDIDO[p.estadoPedido] ?? 'pendiente',
        total: p.total,
      })),
    );
  }
}
