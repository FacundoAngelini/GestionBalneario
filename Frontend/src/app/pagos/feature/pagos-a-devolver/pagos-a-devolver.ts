import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { mensajeAmigable } from '../../../core/utils/errores';
import { formatoFecha, formatoFechaHora } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import {
  dondeSeDevuelve,
  ETIQUETA_MOTIVO_DEVOLUCION,
  ETIQUETA_ORIGEN,
  EstadoDevolucion,
  OrigenDevolucion,
  PagoADevolver,
} from '../../data-access/pago-a-devolver-model';
import { PagoADevolverService } from '../../data-access/pago-a-devolver-service';
import { FormularioDevolucion } from '../../ui/formulario-devolucion/formulario-devolucion';

type FiltroOrigen = 'TODOS' | OrigenDevolucion;

/**
 * Pagos a devolver, para ADMIN y GERENTE. Una sola lista para reservas y pedidos.
 * La devolución se hace a mano (panel de Mercado Pago o caja); acá se registra con el formulario compartido
 * (ui/formulario-devolucion), que también usa el detalle de un pago (C.7).
 */
@Component({
  selector: 'app-pagos-a-devolver',
  imports: [FormularioDevolucion],
  templateUrl: './pagos-a-devolver.html',
  styleUrl: './pagos-a-devolver.css',
})
export class PagosADevolver {
  private readonly servicio = inject(PagoADevolverService);

  protected readonly etiquetaMotivo = ETIQUETA_MOTIVO_DEVOLUCION;
  protected readonly dondeSeDevuelve = dondeSeDevuelve;
  protected readonly formatoFecha = formatoFecha;
  protected readonly formatoFechaHora = formatoFechaHora;

  protected readonly estado = signal<EstadoDevolucion>('PENDIENTE');
  protected readonly origen = signal<FiltroOrigen>('TODOS');
  protected readonly pagos = signal<PagoADevolver[] | null>(null); // null = todavía no cargó
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');

  /** Pago cuyo formulario de devolución está abierto, dentro de su tarjeta. */
  protected readonly registrandoId = signal<string | null>(null);

  protected readonly visibles = computed(() => {
    const filtro = this.origen();
    const lista = this.pagos() ?? [];
    return filtro === 'TODOS' ? lista : lista.filter((p) => p.origen === filtro);
  });
  protected readonly cantidad = computed(() => {
    const lista = this.pagos() ?? [];
    return {
      TODOS: lista.length,
      RESERVA: lista.filter((p) => p.origen === 'RESERVA').length,
      PEDIDO: lista.filter((p) => p.origen === 'PEDIDO').length,
    };
  });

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
        this.pagos.set(lista);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorCarga.set(mensajeAmigable(e, 'No se pudieron cargar los pagos a devolver.'));
      },
    });
  }

  protected verEstado(estado: EstadoDevolucion): void {
    if (this.estado() === estado) return;
    this.estado.set(estado);
    this.registrandoId.set(null);
    this.pagos.set(null);
    this.cargar();
  }

  protected titulo(p: PagoADevolver): string {
    return this.etiquetaMotivo[p.motivo] ?? p.motivo;
  }

  protected montoTexto(monto: number | null, moneda: string | null = 'ARS'): string {
    if (monto === null || monto === undefined) return 'Monto no informado';
    return moneda && moneda !== 'ARS' ? `${formatoPrecio(monto)} (${moneda})` : formatoPrecio(monto);
  }

  protected origenTexto(p: PagoADevolver): string {
    if (!p.origen || !p.origenPublicId) return 'Sin reserva ni pedido asociado';
    return `${ETIQUETA_ORIGEN[p.origen]} ${p.origenPublicId.slice(0, 8).toUpperCase()}`;
  }

  protected pedirDevolucion(p: PagoADevolver): void {
    this.registrandoId.set(p.publicId);
  }

  /** Registrada: deja de estar pendiente, se quita de la lista. */
  protected alRegistrar(id: string): void {
    this.registrandoId.set(null);
    this.pagos.update((lista) => (lista ?? []).filter((p) => p.publicId !== id));
  }

  /** Falló (por ejemplo, otra persona ya la registró): se cierra el formulario y se recarga. */
  protected alFallar(): void {
    this.registrandoId.set(null);
    this.cargar();
  }
}
