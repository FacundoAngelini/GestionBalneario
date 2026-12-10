import { Component, input } from '@angular/core';
import { SolicitudCliente } from '../../data-access/solicitud-model';

/**
 * Filas (dt/dd) propias de cada tipo de solicitud, dentro de la lista `.datos` de su tarjeta:
 * el host usa `display: contents` para que las filas queden en la misma grilla, alineadas. El cambio de DNI suma acá su bloque
 * (DNI actual y DNI pedido) sin tocar la pantalla.
 */
@Component({
  selector: 'app-detalle-solicitud',
  templateUrl: './detalle-solicitud.html',
  host: { style: 'display: contents' },
})
export class DetalleSolicitud {
  readonly solicitud = input.required<SolicitudCliente>();
}
