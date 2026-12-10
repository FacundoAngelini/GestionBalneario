import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { CotizacionEfectivo, MetodoCobroPedido, PagoPedido, TicketPedido } from './pedido-model';

/**
 * Cobros y tickets de pedidos. Quien cobra sale del token; la cotización y el descuento por efectivo
 * los calcula el backend. Para cobrar en efectivo con confirmación, usar CobroEfectivo.
 */
@Service()
export class CobroPedidoService {
  private readonly http = inject(HttpClient);
  private readonly pedidosUrl = `${environment.apiUrl}/pedidos`;

  /** Mesa con la cuenta cerrada, en EFECTIVO o MERCADO_PAGO (posnet). MOZO, CAJERO, GERENTE, ADMIN. */
  cobrarMesa(pedidoPublicId: string, metodoPago: MetodoCobroPedido) {
    return this.http.post<TicketPedido>(`${this.pedidosUrl}/${pedidoPublicId}/cobrar-mesa`, { metodoPago });
  }

  /** Cobro en efectivo de un pedido sin pagar. 409 si ya está cobrado o tiene un pago en curso. */
  cobrarEfectivo(pedidoPublicId: string) {
    return this.http.post<TicketPedido>(`${this.pedidosUrl}/${pedidoPublicId}/cobrar-efectivo`, {});
  }

  /** Total de efectivo calculado en el servidor con el descuento vigente. */
  cotizarEfectivo(pedidoPublicId: string) {
    return this.http.get<CotizacionEfectivo>(`${this.pedidosUrl}/${pedidoPublicId}/cotizacion-efectivo`);
  }

  /** Ticket para reimprimir. 404 si todavía no tiene. MOZO, CAJERO, REPARTIDOR, GERENTE, ADMIN. */
  ticket(pedidoPublicId: string) {
    return this.http.get<TicketPedido>(`${this.pedidosUrl}/${pedidoPublicId}/ticket`);
  }

  /** Pago del pedido. ADMIN, GERENTE, CAJERO, MOZO o el cliente dueño. 404 si no tiene pago. */
  pagoDelPedido(pedidoPublicId: string) {
    return this.http.get<PagoPedido>(`${environment.apiUrl}/pagos/pedido/${pedidoPublicId}`);
  }
}
