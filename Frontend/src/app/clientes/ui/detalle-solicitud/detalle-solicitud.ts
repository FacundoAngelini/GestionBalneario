import { Component, input } from '@angular/core';
import { SolicitudCliente } from '../../data-access/solicitud-model';
import { FotosDni } from '../fotos-dni/fotos-dni';

/**
 * Filas (dt/dd) propias de cada tipo de solicitud, dentro de la lista `.datos` de su tarjeta:
 * el host usa `display: contents` para que las filas queden en la misma grilla, alineadas. El DNI actual ya lo muestra
 * la tarjeta; el cambio de DNI suma el pedido, el comentario y las fotos (que se piden a demanda).
 */
@Component({
  selector: 'app-detalle-solicitud',
  imports: [FotosDni],
  templateUrl: './detalle-solicitud.html',
  host: { style: 'display: contents' },
})
export class DetalleSolicitud {
  readonly solicitud = input.required<SolicitudCliente>();
}
