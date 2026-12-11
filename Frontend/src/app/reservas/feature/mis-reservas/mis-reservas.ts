import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import { formatoFecha, formatoFechaHora, formatoRango, hoyIso } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { ETIQUETA_MODALIDAD, ETIQUETA_TIPO_RECURSO } from '../../../recursos/data-access/recurso-model';
import { plazoDeCancelacionVigente } from '../../data-access/periodo-reserva';
import {
  CLASE_ESTADO,
  ESTADOS_ACTIVOS,
  ETIQUETA_ESTADO_RESERVA,
  HORAS_PARA_CANCELAR,
  Reserva,
  TEXTO_PAGO,
} from '../../data-access/reserva-model';
import { ReservaService } from '../../data-access/reserva-service';
import { SeleccionReserva } from '../../data-access/seleccion-reserva';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensajeAmigable } from '../../../core/utils/errores';
import { firstValueFrom } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { MatIconModule } from '@angular/material/icon';
import {
  DevolucionCliente,
  ETIQUETA_MOTIVO_CLIENTE,
  medioDevolucionCliente,
} from '../../../pagos/data-access/pago-a-devolver-model';
import { PagoADevolverService } from '../../../pagos/data-access/pago-a-devolver-service';

type Vista = 'ACTIVAS' | 'HISTORIAL';

@Component({
  selector: 'app-mis-reservas',
  imports: [RouterLink, MatIconModule],
  templateUrl: './mis-reservas.html',
  styleUrl: './mis-reservas.css',
})
export class MisReservas {
  private readonly auth = inject(AuthClient);
  private readonly reservaService = inject(ReservaService);
  private readonly seleccion = inject(SeleccionReserva);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly pagoADevolverService = inject(PagoADevolverService);

  protected readonly etiquetaEstado = ETIQUETA_ESTADO_RESERVA;
  protected readonly claseEstado = CLASE_ESTADO;
  protected readonly etiquetaModalidad = ETIQUETA_MODALIDAD;
  protected readonly etiquetaTipo = ETIQUETA_TIPO_RECURSO;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly formatoRango = formatoRango;
  protected readonly horasCancelar = HORAS_PARA_CANCELAR;
  protected readonly textoPago = TEXTO_PAGO;
  protected readonly formatoFechaHora = formatoFechaHora;
  protected readonly formatoFecha = formatoFecha;
  protected readonly etiquetaMotivoDevolucion = ETIQUETA_MOTIVO_CLIENTE;
  protected readonly medioDevolucion = medioDevolucionCliente;

 private readonly dialogos = inject(Dialogos);

  private readonly clienteId = this.auth.publicId;

  protected readonly reservas = signal<Reserva[] | null>(null); // null = no cargo todaviaa
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');
  protected readonly vista = signal<Vista>('ACTIVAS');
  protected readonly procesando = signal<string | null>(null); // publicId de la reserva en tramite

  /** Pagos a devolver del cliente (C.6c). Si la carga falla queda vacía: las reservas se muestran igual. */
  private readonly devoluciones = signal<DevolucionCliente[]>([]);

  /** Devoluciones de reservas agrupadas por reserva. */
  private readonly devolucionesPorReserva = computed(() => {
    const mapa = new Map<string, DevolucionCliente[]>();
    for (const d of this.devoluciones()) {
      if (d.origen !== 'RESERVA' || !d.origenPublicId) continue;
      mapa.set(d.origenPublicId, [...(mapa.get(d.origenPublicId) ?? []), d]);
    }
    return mapa;
  });

  protected readonly activas = computed(() =>
    (this.reservas() ?? [])
      .filter((r) => this.esActiva(r))
      .sort((a, b) => a.fechaInicio.localeCompare(b.fechaInicio)),
  );

  protected readonly historial = computed(() =>
    (this.reservas() ?? [])
      .filter((r) => !this.esActiva(r))
      .sort((a, b) => b.fechaInicio.localeCompare(a.fechaInicio)),
  );

  protected readonly visibles = computed(() =>
    this.vista() === 'ACTIVAS' ? this.activas() : this.historial(),
  );

  constructor() {
    this.cargar();
  }

  protected cargar(): void {
    const id = this.clienteId();
    if (!id) {
      this.errorCarga.set('No pudimos identificar tu cuenta. Cerrá sesión y volvé a ingresar.');
      return;
    }
    this.cargando.set(true);
    this.errorCarga.set('');
    this.cargarDevoluciones();
    this.reservaService.misReservas(id).subscribe({
      next: (lista) => {
        this.reservas.set(lista);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorCarga.set(this.mensajeDeError(e));
      },
    });
  }

  private cargarDevoluciones(): void {
    this.pagoADevolverService.misDevoluciones().subscribe({
      next: (lista) => this.devoluciones.set(lista),
      error: () => this.devoluciones.set([]), // no es crítico: sin estas líneas, la pantalla sigue sirviendo
    });
  }

  protected devolucionesDe(r: Reserva): DevolucionCliente[] {
    return this.devolucionesPorReserva().get(r.publicId) ?? [];
  }

  protected esActiva(r: Reserva): boolean {
    return ESTADOS_ACTIVOS.includes(r.estadoReserva);
  }

  protected puedeCancelar(r: Reserva): boolean {
    return this.esActiva(r) && plazoDeCancelacionVigente(r.fechaInicio, HORAS_PARA_CANCELAR);
  }

  protected titulo(r: Reserva): string {
    const nombres = (r.recursosDetalle ?? []).map((x) => x.nombre);
    return nombres.length > 0 ? nombres.join(', ') : 'Reserva';
  }

  protected nombresDe(lista: Reserva[]): string {
    return lista.flatMap((r) => (r.recursosDetalle ?? []).map((x) => x.nombre)).join(', ');
  }

  protected codigo(r: Reserva): string {
    return r.publicId.slice(0, 8);
  }

  // Antes de confirmar, se consulta si se cancela también una cochera
  protected async pedirCancelacion(reserva: Reserva): Promise<void> {
    const clienteId = this.clienteId();
    if (!clienteId) return;

    this.procesando.set(reserva.publicId);
    let cocheras: Reserva[];
    try {
      cocheras = await firstValueFrom(this.reservaService.cocherasDependientes(reserva.publicId));
    } catch (e) {
      this.procesando.set(null);
      void this.dialogos.avisar('error', 'No se pudo consultar la reserva', this.mensajeDeError(e as HttpErrorResponse));
      return;
    }
    this.procesando.set(null);

    const aviso =
      cocheras.length > 0
        ? `\n\nTambién se cancela la cochera asociada (${this.nombresDe(cocheras)}): sin carpa ni sombrilla, no puede mantenerse.`
        : '';
    const confirmado = await this.dialogos.confirmar(
      'Cancelar la reserva',
      `¿Querés cancelar esta reserva?\n${this.titulo(reserva)} · ${formatoRango(reserva.fechaInicio, reserva.fechaFin)}${aviso}\n\nEsta acción no se puede deshacer.`,
      'Sí, cancelar',
      'Volver',
    );
    if (!confirmado) return;

    this.procesando.set(reserva.publicId);
    this.reservaService
      .cancelar({
        publicId: reserva.publicId,
        clientePublicId: clienteId,
        fechaInicio: reserva.fechaInicio,
        fechaFin: reserva.fechaFin,
        cancelarCocherasAsociadas: cocheras.length > 0,
      })
      .subscribe({
        next: () => {
          this.procesando.set(null);
          this.snackBar.open('Reserva cancelada', 'Cerrar', { duration: 5000 });
          this.cargar();
        },
        error: (e: HttpErrorResponse) => {
          this.procesando.set(null);
          void this.dialogos.avisar('error', 'No se pudo cancelar la reserva', this.mensajeDeError(e));
          this.cargar(); // el estado pudo haber cambiado
        },
      });
  }
  // Lleva al catálogo con la modalidad  ya cargadas
  protected reservarDeNuevo(r: Reserva): void {
    const futura = r.fechaInicio >= hoyIso();
    this.seleccion.busqueda.set({
      fechaInicio: futura ? r.fechaInicio : '',
      fechaFin: futura && r.modalidad === 'DIA' ? r.fechaFin : '',
      modalidad: r.modalidad,
    });
    this.router.navigateByUrl(`/${ROUTE_SEGMENTS.catalogo}`);
  }

   private mensajeDeError(e: HttpErrorResponse): string {
    return mensajeAmigable(e, 'Ocurrió un error inesperado. Intentá de nuevo');
  }
}
