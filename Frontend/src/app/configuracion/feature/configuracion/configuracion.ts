import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import { mensajeAmigable } from '../../../core/utils/errores';
import { aIso, desdeIso, formatoFecha, formatoRango } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Temporada } from '../../../recursos/data-access/recurso-model';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import {
  errorDescuento,
  MAX_DESCUENTO_EFECTIVO,
  MIN_DESCUENTO_EFECTIVO,
  montoConDescuento,
} from '../../data-access/configuracion-model';
import { ConfiguracionService } from '../../data-access/configuracion-service';

/** Total de ejemplo para mostrar cómo queda un cobro en efectivo. */
const TOTAL_EJEMPLO = 10_000;

/**
 * Configuración del balneario, solo ADMIN: fechas de la temporada y descuento por efectivo.
 * Las validaciones son las del backend: fin no anterior al inicio (TemporadaServicio) y descuento entre 0 y 50 %
 * (ConfiguracionPagoService). Si el cambio de temporada deja afuera reservas pendientes o confirmadas, el backend
 * responde 422 con la cantidad y se muestra en mensaje-dialog.
 */
@Component({
  selector: 'app-configuracion',
  imports: [FormField, MatDatepickerModule, MatProgressSpinnerModule, RouterLink],
  // Mismo calendario que el catálogo, la carga masiva y los pagos
  providers: [provideNativeDateAdapter(), { provide: MAT_DATE_LOCALE, useValue: 'es-AR' }],
  templateUrl: './configuracion.html',
  styleUrl: './configuracion.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Configuracion {
  private readonly servicio = inject(ConfiguracionService);
  private readonly dialogos = inject(Dialogos);

  protected readonly formatoFecha = formatoFecha;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly minDescuento = MIN_DESCUENTO_EFECTIVO;
  protected readonly maxDescuento = MAX_DESCUENTO_EFECTIVO;
  protected readonly totalEjemplo = TOTAL_EJEMPLO;
  protected readonly rutaPrecios = `/${ROUTE_SEGMENTS.recursos}/${ROUTE_SEGMENTS.precios}`;

  // En pantallas chicas, el calendario se muestra en un modal (como en el catálogo)
  protected readonly esMovil =
    typeof window !== 'undefined' && window.matchMedia('(max-width: 40rem)').matches;

  // ---- Temporada ----
  /** La guardada en el backend; null = todavía no cargó o no hay ninguna. */
  protected readonly temporada = signal<Temporada | null>(null);
  protected readonly cargandoTemporada = signal(true);
  protected readonly errorCargaTemporada = signal('');
  protected readonly guardandoTemporada = signal(false);
  protected readonly datosTemporada = signal<Temporada>({ inicioTemporada: '', finTemporada: '' });

  protected readonly inicioElegido = computed(() => desdeIso(this.datosTemporada().inicioTemporada));
  protected readonly finElegido = computed(() => desdeIso(this.datosTemporada().finTemporada));

  protected readonly errorInicio = computed(() =>
    this.datosTemporada().inicioTemporada ? null : 'La fecha de inicio es obligatoria.',
  );
  protected readonly errorFin = computed(() => {
    const { inicioTemporada, finTemporada } = this.datosTemporada();
    if (!finTemporada) return 'La fecha de fin es obligatoria.';
    if (inicioTemporada && finTemporada < inicioTemporada) return 'El fin no puede ser anterior al inicio.';
    return null;
  });
  protected readonly temporadaCambio = computed(() => {
    const actual = this.temporada();
    const nueva = this.datosTemporada();
    return !actual || actual.inicioTemporada !== nueva.inicioTemporada || actual.finTemporada !== nueva.finTemporada;
  });
  protected readonly puedeGuardarTemporada = computed(
    () => !this.errorInicio() && !this.errorFin() && this.temporadaCambio() && !this.guardandoTemporada(),
  );

  // ---- Descuento por efectivo ----
  /** El guardado en el backend; null = todavía no cargó. */
  protected readonly descuento = signal<number | null>(null);
  protected readonly cargandoDescuento = signal(true);
  protected readonly errorCargaDescuento = signal('');
  protected readonly guardandoDescuento = signal(false);
  protected readonly datosDescuento = signal<{ porcentaje: number | null }>({ porcentaje: null });
  protected readonly fDescuento = form(this.datosDescuento);

  protected readonly errorPorcentaje = computed(() => errorDescuento(this.datosDescuento().porcentaje));
  protected readonly ejemplo = computed(() => {
    const p = this.datosDescuento().porcentaje;
    return this.errorPorcentaje() || p === null ? null : montoConDescuento(TOTAL_EJEMPLO, p);
  });
  protected readonly descuentoCambio = computed(() => this.datosDescuento().porcentaje !== this.descuento());
  protected readonly puedeGuardarDescuento = computed(
    () => !this.errorPorcentaje() && this.descuentoCambio() && !this.guardandoDescuento(),
  );

  constructor() {
    this.cargarTemporada();
    this.cargarDescuento();
  }

  protected cargarTemporada(): void {
    this.cargandoTemporada.set(true);
    this.errorCargaTemporada.set('');
    this.servicio.obtenerTemporada().subscribe({
      next: (t) => {
        this.temporada.set(t);
        this.datosTemporada.set({ ...t });
        this.cargandoTemporada.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargandoTemporada.set(false);
        // Sin temporada cargada el backend responde 400: se puede crear la primera desde acá
        if (e.status === 400) return;
        this.errorCargaTemporada.set(mensajeAmigable(e, 'No se pudo cargar la temporada. Intentá de nuevo.'));
      },
    });
  }

  protected cargarDescuento(): void {
    this.cargandoDescuento.set(true);
    this.errorCargaDescuento.set('');
    this.servicio.obtenerPagos().subscribe({
      next: (c) => {
        this.descuento.set(c.descuentoEfectivo);
        this.datosDescuento.set({ porcentaje: c.descuentoEfectivo });
        this.cargandoDescuento.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargandoDescuento.set(false);
        this.errorCargaDescuento.set(mensajeAmigable(e, 'No se pudo cargar el descuento. Intentá de nuevo.'));
      },
    });
  }

  protected elegirInicio(fecha: Date | null): void {
    this.datosTemporada.update((t) => ({ ...t, inicioTemporada: fecha ? aIso(fecha) : '' }));
  }

  protected elegirFin(fecha: Date | null): void {
    this.datosTemporada.update((t) => ({ ...t, finTemporada: fecha ? aIso(fecha) : '' }));
  }

  protected descartarTemporada(): void {
    const actual = this.temporada();
    this.datosTemporada.set(actual ? { ...actual } : { inicioTemporada: '', finTemporada: '' });
  }

  protected descartarDescuento(): void {
    this.datosDescuento.set({ porcentaje: this.descuento() });
  }

  protected async guardarTemporada(): Promise<void> {
    if (!this.puedeGuardarTemporada()) return;
    const nueva = { ...this.datosTemporada() };
    const confirmado = await this.dialogos.confirmar(
      'Cambiar la temporada',
      `La temporada pasa a ser del ${formatoRango(nueva.inicioTemporada, nueva.finTemporada)}. ` +
        'Las reservas existentes no cambian y las tarifas no se ajustan solas.',
      'Guardar temporada',
    );
    if (!confirmado) return;

    this.guardandoTemporada.set(true);
    try {
      const guardada = await firstValueFrom(this.servicio.guardarTemporada(nueva));
      this.temporada.set(guardada);
      this.datosTemporada.set({ ...guardada });
      void this.dialogos.avisar(
        'exito',
        'Temporada guardada',
        `La temporada es del ${formatoRango(guardada.inicioTemporada, guardada.finTemporada)}.`,
      );
    } catch (e) {
      void this.dialogos.avisar('error', 'No se pudo cambiar la temporada', this.mensajeError(e));
    } finally {
      this.guardandoTemporada.set(false);
    }
  }

  protected async guardarDescuento(): Promise<void> {
    if (!this.puedeGuardarDescuento()) return;
    const porcentaje = this.datosDescuento().porcentaje as number;
    const confirmado = await this.dialogos.confirmar(
      'Cambiar el descuento por efectivo',
      `Desde ahora, todos los cobros en efectivo (reservas y pedidos) llevan ${porcentaje} % de descuento.`,
      'Guardar descuento',
    );
    if (!confirmado) return;

    this.guardandoDescuento.set(true);
    try {
      const guardada = await firstValueFrom(this.servicio.guardarDescuentoEfectivo(porcentaje));
      this.descuento.set(guardada.descuentoEfectivo);
      this.datosDescuento.set({ porcentaje: guardada.descuentoEfectivo });
      void this.dialogos.avisar(
        'exito',
        'Descuento guardado',
        `El descuento por efectivo es ${guardada.descuentoEfectivo} %.`,
      );
    } catch (e) {
      void this.dialogos.avisar('error', 'No se pudo cambiar el descuento', this.mensajeError(e));
    } finally {
      this.guardandoDescuento.set(false);
    }
  }

  private mensajeError(e: unknown): string {
    const porDefecto = 'Ocurrió un error inesperado. Intentá de nuevo.';
    return e instanceof HttpErrorResponse ? mensajeAmigable(e, porDefecto) : porDefecto;
  }
}
