import { Component, computed, input } from '@angular/core';
import { formatoFecha } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { codigoPedido, ETIQUETA_TIPO_PEDIDO, Pedido } from '../../data-access/pedido-model';
import { EtiquetaEstadoPedido } from '../etiqueta-estado-pedido/etiqueta-estado-pedido';

/**
 * Tarjeta de un pedido: lugar, código, cliente, estados, productos y total.
 * Cada pantalla pone sus botones con un elemento que tenga el atributo `acciones`:
 *   <app-tarjeta-pedido [pedido]="p"><div acciones>…</div></app-tarjeta-pedido>
 */
@Component({
  selector: 'app-tarjeta-pedido',
  imports: [EtiquetaEstadoPedido],
  templateUrl: './tarjeta-pedido.html',
  styleUrl: './tarjeta-pedido.css',
})
export class TarjetaPedido {
  readonly pedido = input.required<Pedido>();
  /** Muestra la lista de productos (en cocina siempre; en listas largas se puede ocultar). */
  readonly mostrarDetalle = input(true);
  /** Atenúa la tarjeta mientras se procesa una acción sobre el pedido. */
  readonly procesando = input(false);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly codigo = computed(() => codigoPedido(this.pedido().publicId));
  protected readonly titulo = computed(
    () => this.pedido().ubicacion ?? ETIQUETA_TIPO_PEDIDO[this.pedido().tipoPedido],
  );
  protected readonly fecha = computed(() => formatoFecha(this.pedido().fechaPedido));
}
