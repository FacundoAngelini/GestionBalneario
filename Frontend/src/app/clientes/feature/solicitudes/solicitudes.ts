import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import { mensajeAmigable } from '../../../core/utils/errores';
import { formatoFechaHora } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import {
  ETIQUETA_ESTADO_SOLICITUD,
  ETIQUETA_TIPO_SOLICITUD,
  EstadoSolicitud,
  SolicitudCliente,
  TIPOS_SOLICITUD,
  TipoSolicitud,
} from '../../data-access/solicitud-model';
import { SolicitudService } from '../../data-access/solicitud-service';
import { DetalleSolicitud } from '../../ui/detalle-solicitud/detalle-solicitud';
import { FormularioRechazo } from '../../ui/formulario-rechazo/formulario-rechazo';

type FiltroTipo = 'TODOS' | TipoSolicitud;

/**
 * Solicitudes de los clientes, para ADMIN, GERENTE y ADMINISTRACION: reactivación de cuenta (G.2), cambio
 * de DNI (G.3, con las fotos a demanda) y cancelación de una reserva pagada (ADR 0017). Chips por estado (cada uno pide el suyo al backend), filtro por tipo
 * en el navegador (oculto mientras haya un solo tipo), aprobar con confirmación y rechazar con motivo
 * dentro de la tarjeta.
 */
@Component({
  selector: 'app-solicitudes',
  imports: [RouterLink, DetalleSolicitud, FormularioRechazo],
  templateUrl: './solicitudes.html',
  styleUrl: './solicitudes.css',
})
export class Solicitudes {
  private readonly servicio = inject(SolicitudService);
  private readonly dialogos = inject(Dialogos);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly etiquetaTipo = ETIQUETA_TIPO_SOLICITUD;
  protected readonly etiquetaEstado = ETIQUETA_ESTADO_SOLICITUD;
  protected readonly tipos = TIPOS_SOLICITUD;
  protected readonly hayVariosTipos = TIPOS_SOLICITUD.length > 1;
  protected readonly formatoFechaHora = formatoFechaHora;
  protected readonly rutaClientes = `/${ROUTE_SEGMENTS.clientes}`;

  protected readonly estado = signal<EstadoSolicitud>('PENDIENTE');
  protected readonly tipo = signal<FiltroTipo>('TODOS');
  protected readonly solicitudes = signal<SolicitudCliente[] | null>(null); // null = todavía no cargó
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');

  /** Solicitud cuyo formulario de rechazo está abierto. */
  protected readonly rechazandoId = signal<string | null>(null);
  /** Solicitud que se está aprobando (deshabilita sus botones). */
  protected readonly aprobandoId = signal<string | null>(null);

  protected readonly visibles = computed(() => {
    const filtro = this.tipo();
    const lista = this.solicitudes() ?? [];
    return filtro === 'TODOS' ? lista : lista.filter((s) => s.tipo === filtro);
  });

  protected cantidadDe(tipo: FiltroTipo): number {
    const lista = this.solicitudes() ?? [];
    return tipo === 'TODOS' ? lista.length : lista.filter((s) => s.tipo === tipo).length;
  }

  constructor() {
    this.cargar();
  }

  protected cargar(): void {
    const estado = this.estado();
    this.cargando.set(true);
    this.errorCarga.set('');
    this.servicio.listar(estado).subscribe({
      next: (lista) => {
        if (this.estado() !== estado) return; // se cambió de pestaña mientras cargaba
        this.solicitudes.set(lista);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorCarga.set(mensajeAmigable(e, 'No se pudieron cargar las solicitudes.'));
      },
    });
  }

  protected verEstado(estado: EstadoSolicitud): void {
    if (this.estado() === estado) return;
    this.estado.set(estado);
    this.rechazandoId.set(null);
    this.solicitudes.set(null);
    this.cargar();
  }

  protected nombreCliente(s: SolicitudCliente): string {
    return `${s.clienteNombre} ${s.clienteApellido}`;
  }

  protected claseEstado(s: SolicitudCliente): string {
    if (s.estado === 'APROBADA') return 'estado estado--confirmada';
    if (s.estado === 'RECHAZADA') return 'estado estado--cerrada';
    return 'estado estado--pendiente';
  }

  private textosAprobacion(s: SolicitudCliente): { consecuencia: string; hecho: string } {
    const nombre = this.nombreCliente(s);
    switch (s.tipo) {
      case 'REACTIVACION':
        return {
          consecuencia: `Se reactiva la cuenta de ${nombre} y se le avisa por mail que ya puede ingresar.`,
          hecho: 'Cuenta reactivada.',
        };
      case 'CAMBIO_DNI':
        return {
          consecuencia:
            `El DNI de ${nombre} pasa de ${s.dni} a ${s.dniSolicitado}. Revisá antes que coincida con las fotos. ` +
            'Las fotos se borran y se le avisa por mail.',
          hecho: 'DNI actualizado.',
        };
      case 'CANCELACION_RESERVA': {
        const r = s.reserva;
        const recursos = [...(r?.recursos ?? []), ...(r?.cocherasAsociadas ?? [])].join(', ');
        return {
          consecuencia:
            `Se cancela la reserva de ${nombre} (${recursos}) y el lugar queda libre. ` +
            `Quedan ${formatoPrecio(r?.monto ?? 0)} en "Pagos a devolver" y se le avisa por mail. No se puede deshacer.`,
          hecho: 'Reserva cancelada. El pago quedó para devolver.',
        };
      }
    }
  }

  protected async aprobar(s: SolicitudCliente): Promise<void> {
    const { consecuencia, hecho } = this.textosAprobacion(s);
    const confirmado = await this.dialogos.confirmar('Aprobar la solicitud', consecuencia, 'Aprobar');
    if (!confirmado) return;
    this.aprobandoId.set(s.publicId);
    this.servicio.aprobar(s.publicId).subscribe({
      next: () => {
        this.aprobandoId.set(null);
        this.snackBar.open(`${hecho} Le avisamos al cliente por mail.`, 'Cerrar', { duration: 5000 });
        this.quitar(s.publicId);
      },
      error: (e: HttpErrorResponse) => {
        this.aprobandoId.set(null);
        void this.dialogos.avisar(
          'error',
          'No se pudo aprobar la solicitud',
          mensajeAmigable(e, 'Ocurrió un error inesperado. Intentá de nuevo'),
        );
        this.cargar(); // otra persona pudo haberla resuelto (409)
      },
    });
  }

  /** Resuelta: deja de estar pendiente, se quita de la lista. */
  protected quitar(id: string): void {
    this.rechazandoId.set(null);
    this.solicitudes.update((lista) => (lista ?? []).filter((s) => s.publicId !== id));
  }

  protected alFallar(): void {
    this.rechazandoId.set(null);
    this.cargar();
  }
}
