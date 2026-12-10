import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, output, signal } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensajeAmigable } from '../../../core/utils/errores';
import { aIso, desdeIso, formatoFecha, hoyIso } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import {
  dondeSeDevuelve,
  MAX_MOTIVO_DEVOLUCION,
  MIN_MOTIVO_DEVOLUCION,
  PagoADevolver,
} from '../../data-access/pago-a-devolver-model';
import { PagoADevolverService } from '../../data-access/pago-a-devolver-service';

interface DatosDevolucion {
  fecha: string;
  monto: number | null;
  motivo: string;
}

// @Digits(integer = 10, fraction = 2) del backend
const MONTO_MAXIMO = 9_999_999_999.99;

/**
 * Formulario para registrar la devolución de un pago a devolver (C.6b), compartido por "Pagos a devolver" y el
 * detalle de un pago (C.7). Solo ADMIN y GERENTE: quien lo muestra decide. Las validaciones son las del backend
 * (RegistrarDevolucionDTO y PagoADevolverService). Manda el PUT, avisa el éxito con un snackbar y el error con
 * mensaje-dialog; emite registrada (con la respuesta) o fallida (quien lo usa recarga: otra persona pudo registrarla).
 */
@Component({
  selector: 'app-formulario-devolucion',
  imports: [FormField, MatDatepickerModule],
  // Mismo calendario que el catálogo y la carga masiva
  providers: [provideNativeDateAdapter(), { provide: MAT_DATE_LOCALE, useValue: 'es-AR' }],
  templateUrl: './formulario-devolucion.html',
  styleUrl: './formulario-devolucion.css',
})
export class FormularioDevolucion {
  private readonly servicio = inject(PagoADevolverService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialogos = inject(Dialogos);

  readonly pago = input.required<PagoADevolver>();
  readonly registrada = output<PagoADevolver>();
  readonly cancelada = output<void>();
  readonly fallida = output<void>();

  protected readonly dondeSeDevuelve = dondeSeDevuelve;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly minMotivo = MIN_MOTIVO_DEVOLUCION;
  protected readonly maxMotivo = MAX_MOTIVO_DEVOLUCION;

  // En pantallas chicas, el calendario se muestra en un modal (como en el catálogo)
  protected readonly esMovil =
    typeof window !== 'undefined' && window.matchMedia('(max-width: 40rem)').matches;

  protected readonly procesando = signal(false);
  /** Arranca con hoy y el monto del pago; vuelve a eso si cambia el pago. */
  protected readonly datos = linkedSignal<DatosDevolucion>(() => ({ fecha: hoyIso(), monto: this.pago().monto, motivo: '' }));
  protected readonly f = form(this.datos);

  /** Fecha en que entró el pago a devolver: el backend no acepta una devolución anterior. */
  private readonly desdeFecha = computed(() => this.pago().fechaRegistro.slice(0, 10));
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
    const total = this.pago().monto;
    const monto = this.datos().monto;
    return total !== null && monto !== null && monto >= 0.01 && monto < total;
  });

  protected readonly errorFecha = computed(() => {
    const fecha = this.datos().fecha;
    if (!fecha) return 'La fecha de la devolución es obligatoria.';
    if (fecha > hoyIso()) return 'La fecha de la devolución no puede ser futura.';
    const desde = this.desdeFecha();
    if (fecha < desde) return `No puede ser anterior a la del pago (${formatoFecha(desde)}).`;
    return null;
  });

  protected readonly errorMonto = computed(() => {
    const total = this.pago().monto;
    const monto = this.datos().monto;
    if (monto === null || monto === undefined || Number.isNaN(monto)) return 'El monto devuelto es obligatorio.';
    if (monto < 0.01) return 'El monto devuelto tiene que ser mayor a 0.';
    if (!/^\d+(\.\d{1,2})?$/.test(String(monto))) return 'El monto admite hasta 2 decimales.';
    if (total !== null && monto > total) return `No puede superar el monto del pago (${formatoPrecio(total)}).`;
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

  protected elegirFecha(fecha: Date | null): void {
    this.datos.update((d) => ({ ...d, fecha: fecha ? aIso(fecha) : '' }));
  }

  protected descartar(): void {
    this.cancelada.emit();
  }

  protected confirmar(): void {
    if (!this.formularioValido() || this.procesando()) return;
    const { fecha, monto, motivo } = this.datos();
    this.procesando.set(true);
    this.servicio
      .registrarDevolucion(this.pago().publicId, { fecha, monto: monto as number, motivo: motivo.trim() })
      .subscribe({
        next: (respuesta) => {
          this.procesando.set(false);
          this.snackBar.open('Devolución registrada', 'Cerrar', { duration: 5000 });
          this.registrada.emit(respuesta);
        },
        error: (e: HttpErrorResponse) => {
          this.procesando.set(false);
          void this.dialogos.avisar(
            'error',
            'No se pudo registrar la devolución',
            mensajeAmigable(e, 'Ocurrió un error inesperado. Intentá de nuevo'),
          );
          this.fallida.emit(); // otra persona pudo haberla registrado (409)
        },
      });
  }
}
