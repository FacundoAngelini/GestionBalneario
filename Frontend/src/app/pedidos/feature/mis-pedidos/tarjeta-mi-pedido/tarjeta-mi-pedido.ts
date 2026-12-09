import { Component, computed, input, output } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { formatoFecha, formatoFechaHora } from '../../../../core/utils/fechas';
import { formatoPrecio } from '../../../../core/utils/moneda';
import {
  DevolucionCliente,
  ETIQUETA_MOTIVO_CLIENTE,
  medioDevolucionCliente,
} from '../../../../pagos/data-access/pago-a-devolver-model';
import { codigoPedido, ETIQUETA_TIPO_PEDIDO, Pedido } from '../../../data-access/pedido-model';
import { EtiquetaEstadoPedido } from '../../../ui/etiqueta-estado-pedido/etiqueta-estado-pedido';
import { lineasDePedido, ResumenCuenta } from '../../../ui/resumen-cuenta/resumen-cuenta';
import {
  formatoCuentaRegresiva,
  mostrarEstadoCocina,
  msParaPagar,
  puedeCancelar,
  puedePagar,
} from '../pedido-cliente';

/**
 * Un pedido del cliente (F.6). Va aparte de TarjetaPedido (la del personal) porque el cliente ve el plazo para
 * pagar, el estado de cocina solo cuando ya pagó, sus devoluciones y botones de pagar o cancelar.
 */
@Component({
  selector: 'app-tarjeta-mi-pedido',
  imports: [EtiquetaEstadoPedido, ResumenCuenta, MatIconModule],
  templateUrl: './tarjeta-mi-pedido.html',
  styleUrl: './tarjeta-mi-pedido.css',
})
export class TarjetaMiPedido {
  readonly pedido = input.required<Pedido>();
  /** Hora actual en milisegundos: la pantalla la avanza cada segundo para la cuenta regresiva. */
  readonly ahora = input.required<number>();
  readonly procesando = input(false);
  readonly devoluciones = input<readonly DevolucionCliente[]>([]);
  readonly pagar = output<Pedido>();
  readonly cancelar = output<Pedido>();

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly formatoFecha = formatoFecha;
  protected readonly etiquetaMotivo = ETIQUETA_MOTIVO_CLIENTE;
  protected readonly medioDevolucion = medioDevolucionCliente;

  protected readonly titulo = computed(
    () => this.pedido().ubicacion ?? ETIQUETA_TIPO_PEDIDO[this.pedido().tipoPedido],
  );
  protected readonly codigo = computed(() => codigoPedido(this.pedido().publicId));
  protected readonly cuando = computed(() => {
    const p = this.pedido();
    return p.fechaCreacion ? formatoFechaHora(p.fechaCreacion) : formatoFecha(p.fechaPedido);
  });
  protected readonly lineas = computed(() => lineasDePedido(this.pedido()));
  protected readonly cocina = computed(() =>
    mostrarEstadoCocina(this.pedido().estadoPedido) ? this.pedido().estadoCocina : null,
  );
  protected readonly restante = computed(() => msParaPagar(this.pedido(), this.ahora()));
  protected readonly cuentaRegresiva = computed(() => formatoCuentaRegresiva(this.restante() ?? 0));
  protected readonly puedePagar = computed(() => puedePagar(this.pedido(), this.ahora()));
  protected readonly puedeCancelar = computed(() => puedeCancelar(this.pedido(), this.ahora()));
}
