import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensajeAmigable } from '../../../core/utils/errores';
import { aIso, desdeIso, formatoFecha, formatoFechaHora, hoyIso } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import {
  dondeSeDevuelve,
  ETIQUETA_MOTIVO_DEVOLUCION,
  ETIQUETA_ORIGEN,
  EstadoDevolucion,
  MAX_MOTIVO_DEVOLUCION,
  MIN_MOTIVO_DEVOLUCION,
  OrigenDevolucion,
  PagoADevolver,
} from '../../data-access/pago-a-devolver-model';
import { PagoADevolverService } from '../../data-access/pago-a-devolver-service';

type FiltroOrigen = 'TODOS' | OrigenDevolucion;

interface DatosDevolucion {
  fecha: string;
  monto: number | null;
  motivo: string;
}

// @Digits(integer = 10, fraction = 2) del backend
const MONTO_MAXIMO = 9_999_999_999.99;

/**
 * Pagos a devolver, para ADMIN y GERENTE. Una sola lista para reservas y pedidos.
 * La devolución se hace a mano (panel de Mercado Pago o caja); acá se registra con fecha, monto y motivo.
 * Las validaciones son las mismas que las del backend (RegistrarDevolucionDTO y PagoADevolverService).
 */
@Component({
  selector: 'app-pagos-a-devolver',
  imports: [FormField, MatDatepickerModule],
  // Mismo calendario que el catálogo y la carga masiva
  providers: [provideNativeDateAdapter(), { provide: MAT_DATE_LOCALE, useValue: 'es-AR' }],
  templateUrl: './pagos-a-devolver.html',
  styleUrl: './pagos-a-devolver.css',
})
export class PagosADevolver {
  private readonly servicio = inject(PagoADevolverService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialogos = inject(Dialogos);

  protected readonly etiquetaMotivo = ETIQUETA_MOTIVO_DEVOLUCION;
  protected readonly dondeSeDevuelve = dondeSeDevuelve;
  protected readonly formatoFecha = formatoFecha;
  protected readonly formatoFechaHora = formatoFechaHora;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly minMotivo = MIN_MOTIVO_DEVOLUCION;
  protected readonly maxMotivo = MAX_MOTIVO_DEVOLUCION;

  // En pantallas chicas, el calendario se muestra en un modal (como en el catálogo)
  protected readonly esMovil =
    typeof window !== 'undefined' && window.matchMedia('(max-width: 40rem)').matches;

  protected readonly estado = signal<EstadoDevolucion>('PENDIENTE');
  protected readonly origen = signal<FiltroOrigen>('TODOS');
  protected readonly pagos = signal<PagoADevolver[] | null>(null); // null = todavía no cargó
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');

  // Formulario de devolución, dentro de la tarjeta del pago
  protected readonly registrandoId = signal<string | null>(null);
  protected readonly procesando = signal(false);
  protected readonly datos = signal<DatosDevolucion>({ fecha: hoyIso(), monto: null, motivo: '' });
  protected readonly f = form(this.datos);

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

  private readonly enTramite = computed(() => (this.pagos() ?? []).find((p) => p.publicId === this.registrandoId()) ?? null);

  /** Fecha en que entró el pago a devolver: el backend no acepta una devolución anterior. */
  private readonly desdeFecha = computed(() => this.enTramite()?.fechaRegistro.slice(0, 10) ?? hoyIso());
  // Límites del calendario: los días fuera de rango quedan deshabilitados
  protected readonly fechaMinima = computed(() => desdeIso(this.desdeFecha()));
  protected readonly fechaMaxima = computed(() => desdeIso(hoyIso()));
  protected readonly fechaElegida = computed(() => desdeIso(this.datos().fecha));
  protected readonly rangoFechas = computed(() => {
    const desde = this.desdeFecha();
    return desde >= hoyIso() ? 'Solo hoy: el pago entró hoy.' : `Entre el ${formatoFecha(desde)} y hoy.`;
  });

  /** Devolución por menos que el pago: el pago queda cerrado con ese monto. */
  protected readonly esParcial = computed(() => {
    const pago = this.enTramite();
    const monto = this.datos().monto;
    return !!pago && pago.monto !== null && monto !== null && monto >= 0.01 && monto < pago.monto;
  });

  protected readonly errorFecha = computed(() => {
    const pago = this.enTramite();
    const fecha = this.datos().fecha;
    if (!pago) return null;
    if (!fecha) return 'La fecha de la devolución es obligatoria.';
    if (fecha > hoyIso()) return 'La fecha de la devolución no puede ser futura.';
    const desde = pago.fechaRegistro.slice(0, 10);
    if (fecha < desde) return `No puede ser anterior a la del pago (${formatoFecha(desde)}).`;
    return null;
  });

  protected readonly errorMonto = computed(() => {
    const pago = this.enTramite();
    const monto = this.datos().monto;
    if (!pago) return null;
    if (monto === null || monto === undefined || Number.isNaN(monto)) return 'El monto devuelto es obligatorio.';
    if (monto < 0.01) return 'El monto devuelto tiene que ser mayor a 0.';
    if (!/^\d+(\.\d{1,2})?$/.test(String(monto))) return 'El monto admite hasta 2 decimales.';
    if (pago.monto !== null && monto > pago.monto) {
      return `No puede superar el monto del pago (${formatoPrecio(pago.monto)}).`;
    }
    if (monto > MONTO_MAXIMO) return 'El monto es demasiado grande.';
    return null;
  });

  protected readonly largoMotivo = computed(() => this.datos().motivo.trim().length);
  /** El error de largo se muestra recién cuando se empezó a escribir. */
  protected readonly errorMotivo = computed(() => {
    const largo = this.largoMotivo();
    return (largo > 0 && largo < MIN_MOTIVO_DEVOLUCION) || largo > MAX_MOTIVO_DEVOLUCION;
  });

  protected readonly formularioValido = computed(
    () =>
      !this.errorFecha() &&
      !this.errorMonto() &&
      this.largoMotivo() >= MIN_MOTIVO_DEVOLUCION &&
      this.largoMotivo() <= MAX_MOTIVO_DEVOLUCION,
  );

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
    this.datos.set({ fecha: hoyIso(), monto: p.monto, motivo: '' });
    this.registrandoId.set(p.publicId);
  }

  protected elegirFecha(fecha: Date | null): void {
    this.datos.update((d) => ({ ...d, fecha: fecha ? aIso(fecha) : '' }));
  }

  protected descartar(): void {
    this.registrandoId.set(null);
  }

  protected confirmar(): void {
    const id = this.registrandoId();
    if (!id || !this.formularioValido() || this.procesando()) return;
    const { fecha, monto, motivo } = this.datos();
    this.procesando.set(true);
    this.servicio.registrarDevolucion(id, { fecha, monto: monto as number, motivo: motivo.trim() }).subscribe({
      next: () => {
        this.procesando.set(false);
        this.registrandoId.set(null);
        this.pagos.update((lista) => (lista ?? []).filter((p) => p.publicId !== id));
        this.snackBar.open('Devolución registrada', 'Cerrar', { duration: 5000 });
      },
      error: (e: HttpErrorResponse) => {
        this.procesando.set(false);
        this.registrandoId.set(null);
        void this.dialogos.avisar(
          'error',
          'No se pudo registrar la devolución',
          mensajeAmigable(e, 'Ocurrió un error inesperado. Intentá de nuevo'),
        );
        this.cargar(); // otra persona pudo haberla registrado (409)
      },
    });
  }
}
