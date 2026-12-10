import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ROLES_PERSONAL, ROLES_REGISTRAN_DEVOLUCION } from '../../../auth/data-access/roles.constants';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import { mensajeAmigable } from '../../../core/utils/errores';
import { formatoFecha, formatoFechaHora, formatoRango } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import {
  CLASE_ESTADO,
  ETIQUETA_ESTADO_RESERVA,
  ETIQUETA_METODO_PAGO,
} from '../../../reservas/data-access/reserva-model';
import { dondeSeDevuelve, ETIQUETA_MOTIVO_DEVOLUCION, PagoADevolver } from '../../data-access/pago-a-devolver-model';
import {
  CLASE_ESTADO_PAGO,
  codigoOrigen,
  ETIQUETA_ESTADO_COCINA,
  ETIQUETA_ESTADO_PAGO,
  ETIQUETA_ESTADO_PEDIDO,
  ETIQUETA_TIPO_PAGO,
  ETIQUETA_TIPO_PEDIDO,
  marcaDevolucion,
  PagoDetalle as Detalle,
} from '../../data-access/pago-model';
import { PagoService } from '../../data-access/pago-service';
import { FormularioDevolucion } from '../../ui/formulario-devolucion/formulario-devolucion';

/**
 * Detalle de un pago (C.7): datos del cobro, vínculo a su reserva (Gestión de reservas filtrada por código) o
 * datos de su pedido (todavía no hay pantalla de pedidos: punto 3), y sus pagos a devolver.
 * Registrar una devolución: solo ADMIN y GERENTE, con el formulario compartido.
 */
@Component({
  selector: 'app-pago-detalle',
  imports: [RouterLink, FormularioDevolucion],
  templateUrl: './pago-detalle.html',
  styleUrl: './pago-detalle.css',
})
export class PagoDetalle {
  private readonly servicio = inject(PagoService);
  private readonly auth = inject(AuthClient);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('publicId') ?? '';

  protected readonly etiquetaTipo = ETIQUETA_TIPO_PAGO;
  protected readonly etiquetaEstado = ETIQUETA_ESTADO_PAGO;
  protected readonly claseEstado = CLASE_ESTADO_PAGO;
  protected readonly etiquetaMetodo = ETIQUETA_METODO_PAGO;
  protected readonly etiquetaReserva = ETIQUETA_ESTADO_RESERVA;
  protected readonly claseReserva = CLASE_ESTADO;
  protected readonly etiquetaPedido = ETIQUETA_ESTADO_PEDIDO;
  protected readonly etiquetaCocina = ETIQUETA_ESTADO_COCINA;
  protected readonly etiquetaTipoPedido = ETIQUETA_TIPO_PEDIDO;
  protected readonly etiquetaMotivo = ETIQUETA_MOTIVO_DEVOLUCION;
  protected readonly dondeSeDevuelve = dondeSeDevuelve;
  protected readonly codigoOrigen = codigoOrigen;
  protected readonly marcaDevolucion = marcaDevolucion;
  protected readonly formatoFecha = formatoFecha;
  protected readonly formatoFechaHora = formatoFechaHora;
  protected readonly formatoRango = formatoRango;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly rutaPagos = `/${ROUTE_SEGMENTS.pagos}`;
  protected readonly rutaGestionReservas = `/${ROUTE_SEGMENTS.reservas}/${ROUTE_SEGMENTS.gestionReservas}`;

  protected readonly puedeRegistrar = computed(() => this.auth.tieneAlgunRol(ROLES_REGISTRAN_DEVOLUCION));
  /** Gestión de reservas es del personal (ADMIN, GERENTE y ADMINISTRACION). */
  protected readonly puedeVerReserva = computed(() => this.auth.tieneAlgunRol(ROLES_PERSONAL));

  protected readonly pago = signal<Detalle | null>(null);
  protected readonly cargando = signal(false);
  protected readonly error = signal('');
  /** Pago a devolver cuyo formulario está abierto. */
  protected readonly registrandoId = signal<string | null>(null);

  constructor() {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set('');
    this.servicio.detalle(this.id).subscribe({
      next: (d) => {
        this.pago.set(d);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.error.set(
          e.status === 403
            ? 'No tenés permiso para ver este pago.'
            : e.status === 404
              ? 'El pago no existe.'
              : mensajeAmigable(e, 'No se pudo cargar el pago. Intentá de nuevo.'),
        );
      },
    });
  }

  protected montoTexto(monto: number | null, moneda: string | null = 'ARS'): string {
    if (monto === null || monto === undefined) return 'Monto no informado';
    return moneda && moneda !== 'ARS' ? `${formatoPrecio(monto)} (${moneda})` : formatoPrecio(monto);
  }

  /** Registrada o fallida (otra persona pudo registrarla): se cierra el formulario y se vuelve a pedir el pago. */
  protected alTerminar(): void {
    this.registrandoId.set(null);
    this.cargar();
  }

  protected trackDevolucion(d: PagoADevolver): string {
    return d.publicId;
  }
}
