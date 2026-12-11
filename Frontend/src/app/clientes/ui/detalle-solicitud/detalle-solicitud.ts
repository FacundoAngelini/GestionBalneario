import { Component, input } from '@angular/core';
import { formatoRango } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { ETIQUETA_ESTADO_RESERVA, ETIQUETA_METODO_PAGO } from '../../../reservas/data-access/reserva-model';
import { SolicitudCliente } from '../../data-access/solicitud-model';
import { FotosDni } from '../fotos-dni/fotos-dni';

/**
 * Filas (dt/dd) propias de cada tipo de solicitud, dentro de la lista `.datos` de su tarjeta:
 * el host usa `display: contents` para que las filas queden en la misma grilla, alineadas. El DNI actual ya lo muestra
 * la tarjeta; el cambio de DNI suma el pedido, el comentario y las fotos (que se piden a demanda). La cancelación
 * muestra la reserva, sus fechas y lo que hay que devolver.
 */
@Component({
  selector: 'app-detalle-solicitud',
  imports: [FotosDni],
  templateUrl: './detalle-solicitud.html',
  host: { style: 'display: contents' },
})
export class DetalleSolicitud {
  readonly solicitud = input.required<SolicitudCliente>();

  protected readonly etiquetaEstado = ETIQUETA_ESTADO_RESERVA;
  protected readonly etiquetaMetodo = ETIQUETA_METODO_PAGO;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly formatoRango = formatoRango;
}
