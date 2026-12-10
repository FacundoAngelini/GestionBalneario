import { Component, computed, input } from '@angular/core';
import {
  CLASE_ESTADO_COCINA,
  CLASE_ESTADO_PEDIDO,
  EstadoCocina,
  EstadoPedido,
  ETIQUETA_ESTADO_COCINA,
  ETIQUETA_ESTADO_PEDIDO,
} from '../../data-access/pedido-model';

/**
 * Chips del estado de pago y del de cocina (son independientes). Se muestra el que venga.
 * Sin pagar y con pagaAlEntregar dice "Paga al entregar".
 */
@Component({
  selector: 'app-etiqueta-estado-pedido',
  templateUrl: './etiqueta-estado-pedido.html',
  styleUrl: './etiqueta-estado-pedido.css',
})
export class EtiquetaEstadoPedido {
  readonly pago = input<EstadoPedido | null>(null);
  readonly cocina = input<EstadoCocina | null>(null);
  readonly pagaAlEntregar = input(false);

  protected readonly textoPago = computed(() => {
    const pago = this.pago();
    if (!pago) return '';
    return pago === 'PENDIENTE_PAGO' && this.pagaAlEntregar() ? 'Paga al entregar' : ETIQUETA_ESTADO_PEDIDO[pago];
  });
  protected readonly clasePago = computed(() => {
    const pago = this.pago();
    return pago ? CLASE_ESTADO_PEDIDO[pago] : '';
  });
  protected readonly textoCocina = computed(() => {
    const cocina = this.cocina();
    return cocina ? ETIQUETA_ESTADO_COCINA[cocina] : '';
  });
  protected readonly claseCocina = computed(() => {
    const cocina = this.cocina();
    return cocina ? CLASE_ESTADO_COCINA[cocina] : '';
  });
}
