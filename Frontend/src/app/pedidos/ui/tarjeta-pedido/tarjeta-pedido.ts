import { Component, computed, input } from '@angular/core';
import { formatoFecha } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import {
  codigoPedido,
  DetallePedido,
  ETIQUETA_ESTADO_COCINA,
  ETIQUETA_TIPO_PEDIDO,
  horaDe,
  partirUbicacion,
  Pedido,
} from '../../data-access/pedido-model';

/** Color de la cabecera. */
export type TonoTarjeta = 'advertencia' | 'info' | 'exito' | 'error' | 'neutro';

/**
 * Tarjeta de un pedido: cabecera de color con el lugar y el estado, productos, importe y botones al pie.
 * Sin `estado` ni `tono` muestra el estado de pago. Cada pantalla pone sus botones con el atributo `acciones`:
 *   <app-tarjeta-pedido [pedido]="p"><button acciones class="btn btn--primary">…</button></app-tarjeta-pedido>
 */
@Component({
  selector: 'app-tarjeta-pedido',
  templateUrl: './tarjeta-pedido.html',
  styleUrl: './tarjeta-pedido.css',
})
export class TarjetaPedido {
  readonly pedido = input.required<Pedido>();
  /** Productos a mostrar; null: todos los del pedido. */
  readonly detalles = input<DetallePedido[] | null>(null);
  /** Texto de la cabecera; null: el estado de pago. */
  readonly estado = input<string | null>(null);
  readonly tono = input<TonoTarjeta | null>(null);
  readonly mostrarCocina = input(false);
  readonly mostrarImporte = input(true);
  /** Atenúa la tarjeta y muestra "Procesando…" en lugar del estado mientras se procesa una acción sobre el pedido. */
  readonly procesando = input(false);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly codigo = computed(() => codigoPedido(this.pedido().publicId));
  protected readonly lugar = computed(() => {
    const pedido = this.pedido();
    const { lugar, pasillo } = partirUbicacion(pedido.ubicacion);
    return { nombre: lugar || ETIQUETA_TIPO_PEDIDO[pedido.tipoPedido], pasillo };
  });
  protected readonly momento = computed(
    () => `${formatoFecha(this.pedido().fechaPedido)}, ${horaDe(this.pedido().fechaCreacion)}`,
  );
  protected readonly lineas = computed(() => this.detalles() ?? this.pedido().detalles);
  protected readonly cocina = computed(() => {
    const { estadoCocina, estadoPedido } = this.pedido();
    return this.mostrarCocina() && estadoCocina && estadoPedido !== 'CANCELADO' ? ETIQUETA_ESTADO_COCINA[estadoCocina] : null;
  });

  private readonly pago = computed<{ texto: string; tono: TonoTarjeta }>(() => {
    const pedido = this.pedido();
    if (pedido.estadoPedido === 'CANCELADO') return { texto: 'Cancelado', tono: 'error' };
    if (pedido.estadoPedido !== 'PENDIENTE_PAGO') return { texto: 'Pagado', tono: 'exito' };
    if (pedido.tipoPedido === 'MESA' && !pedido.cuentaCerrada) return { texto: 'Cuenta abierta', tono: 'info' };
    return { texto: pedido.pagaAlEntregar ? 'Paga al entregar' : 'Por cobrar', tono: 'advertencia' };
  });
  protected readonly textoEstado = computed(() => this.estado() ?? this.pago().texto);
  protected readonly clase = computed(() => `tarjeta tarjeta--${this.tono() ?? this.pago().tono}`);

  /** "Efectivo, 10 % de descuento", "Mercado Pago (posnet)" o "Mercado Pago online". */
  protected readonly comoSeCobro = computed(() => {
    const cobro = this.pedido().cobro;
    if (!cobro) return '';
    if (cobro.metodoPago === 'EFECTIVO') {
      return cobro.descuentoPorcentaje > 0 ? `Efectivo, ${cobro.descuentoPorcentaje} % de descuento` : 'Efectivo';
    }
    return cobro.online ? 'Mercado Pago online' : 'Mercado Pago (posnet)';
  });
}
