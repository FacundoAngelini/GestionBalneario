import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import {
  DetallePedido,
  DetallePedidoRequest,
  FiltrosPedidos,
  Pedido,
  PedidoMesaRequest,
  PedidoOnlineRequest,
  PedidoPresencialRequest,
  PedidoPresencialResponse,
} from './pedido-model';

/**
 * Alta, consulta, cocina, reparto y cancelación de pedidos (PedidoController).
 * La cuenta de mesa está en CuentaMesaService y los cobros en CobroPedidoService.
 * El alcance por lugar lo aplica el backend: mozo solo mesas, repartidor solo carpas y sombrillas (403 si no).
 */
@Service()
export class PedidoService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/pedidos`;

  /** Personal o cliente dueño del pedido (esDuenioDelPedido). */
  obtener(publicId: string) {
    return this.http.get<Pedido>(`${this.apiUrl}/${publicId}`);
  }

  /** Pedidos del cliente logueado (solo CLIENTE; el cliente sale del token), del más nuevo al más viejo. */
  misPedidos() {
    return this.http.get<Pedido[]>(`${this.apiUrl}/mios`);
  }

  /** ADMIN, GERENTE, CAJERO, MOZO y REPARTIDOR. Solo manda los filtros presentes. */
  listar(filtros: FiltrosPedidos = {}) {
    let params = new HttpParams();
    if (filtros.tipoPedido) params = params.set('tipoPedido', filtros.tipoPedido);
    if (filtros.estadoPedido) params = params.set('estadoPedido', filtros.estadoPedido);
    if (filtros.fecha) params = params.set('fecha', filtros.fecha);
    return this.http.get<Pedido[]>(this.apiUrl, { params });
  }

  /** Abre la cuenta de una mesa (MOZO, CAJERO, GERENTE, ADMIN). Una sola cuenta abierta por mesa. */
  crearMesa(request: PedidoMesaRequest) {
    return this.http.post<Pedido>(`${this.apiUrl}/mesa`, request);
  }

  /**
   * Pedido online a la carpa o sombrilla (CLIENTE, con su propio clienteId): queda PENDIENTE_PAGO con linkPago de
   * 10 minutos. Exige una reserva CONFIRMADA de ese lugar que incluya hoy (si no, 422).
   */
  crearOnline(request: PedidoOnlineRequest) {
    return this.http.post<Pedido>(`${this.apiUrl}/lugar/online`, request);
  }

  /** Pedido para llevar del cajero (CAJERO, GERENTE, ADMIN). Ticket null si paga al entregar. */
  crearPresencial(request: PedidoPresencialRequest) {
    return this.http.post<PedidoPresencialResponse>(`${this.apiUrl}/lugar/presencial`, request);
  }

  /** Agrega una línea a una mesa abierta y sin cobrar. */
  agregarDetalle(pedidoPublicId: string, request: DetallePedidoRequest) {
    return this.http.post<DetallePedido>(`${this.apiUrl}/${pedidoPublicId}/detalles`, request);
  }

  /** Quita una línea de una mesa abierta y sin cobrar (204). */
  quitarDetalle(detallePublicId: string) {
    return this.http.delete<void>(`${this.apiUrl}/detalles/${detallePublicId}`);
  }

  /** Pendientes, en preparación y listos, del más viejo al más nuevo (COCINERO, CAJERO, GERENTE, ADMIN). */
  cocina() {
    return this.http.get<Pedido[]>(`${this.apiUrl}/cocina`);
  }

  /** Carpas y sombrillas listas para llevar (REPARTIDOR, CAJERO, GERENTE, ADMIN). */
  reparto() {
    return this.http.get<Pedido[]>(`${this.apiUrl}/reparto`);
  }

  /** Pedidos de hoy con algún producto entregado, el más nuevo primero. MOZO ve mesas; REPARTIDOR, carpas y sombrillas. */
  entregadosDeHoy() {
    return this.http.get<Pedido[]>(`${this.apiUrl}/entregados`);
  }

  /** Mesas con algún producto LISTO para llevar (filtro del servidor); puede tener otros en preparación. */
  pedidosMesaListos() {
    return this.http.get<Pedido[]>(`${this.apiUrl}/mesas/pedidos-listos`);
  }

  marcarPreparando(pedidoPublicId: string) {
    return this.http.patch<Pedido>(`${this.apiUrl}/${pedidoPublicId}/preparando`, {});
  }

  marcarListo(pedidoPublicId: string) {
    return this.http.patch<Pedido>(`${this.apiUrl}/${pedidoPublicId}/listo`, {});
  }

  /** Un pedido que paga al entregar se cobra antes (cobrar-efectivo); si no, 400. */
  marcarEntregado(pedidoPublicId: string) {
    return this.http.patch<Pedido>(`${this.apiUrl}/${pedidoPublicId}/entregado`, {});
  }

  /** Cancela un pedido sin pagar (204). El repartidor no cancela los que pagan al entregar (403). */
  cancelar(pedidoPublicId: string) {
    return this.http.patch<void>(`${this.apiUrl}/${pedidoPublicId}/cancelar`, {});
  }

  /** Cancela un pedido pagado con motivo (CAJERO, GERENTE, ADMIN): queda en pagos a devolver (204). */
  cancelarPagado(pedidoPublicId: string, motivo: string) {
    return this.http.patch<void>(`${this.apiUrl}/${pedidoPublicId}/cancelar-pagado`, { motivo });
  }
}
