import { Component, computed, input } from '@angular/core';
import { formatoFechaHora } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { ETIQUETA_METODO_PAGO } from '../../../reservas/data-access/reserva-model';
import { TicketPedido } from '../../data-access/pedido-model';

/**
 * Ticket de un pedido pagado, listo para imprimir con "Imprimir" (window.print()).
 * Va dentro de la página, nunca en un diálogo: la impresión oculta los diálogos (.cdk-overlay-container).
 * Al imprimir se ocultan header, menú y footer; lo demás de la pantalla que no deba salir lleva `.no-imprimir`.
 */
@Component({
  selector: 'app-ticket-pedido',
  templateUrl: './ticket-pedido.html',
  styleUrl: './ticket-pedido.css',
})
export class TicketPedidoVista {
  readonly ticket = input.required<TicketPedido>();
  /** Muestra el botón "Imprimir". */
  readonly conBotonImprimir = input(true);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly fecha = computed(() => formatoFechaHora(this.ticket().fechaTicket));
  protected readonly metodo = computed(() => ETIQUETA_METODO_PAGO[this.ticket().metodoPago] ?? this.ticket().metodoPago);
  protected readonly codigo = computed(() => this.ticket().ticketPublicId.slice(0, 8));
  protected readonly hayDescuento = computed(() => this.ticket().descuentoMonto > 0);

  protected imprimir(): void {
    window.print();
  }
}
