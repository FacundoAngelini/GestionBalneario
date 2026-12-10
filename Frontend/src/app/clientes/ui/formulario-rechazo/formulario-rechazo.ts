import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensajeAmigable } from '../../../core/utils/errores';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { MAX_MOTIVO_RECHAZO, MIN_MOTIVO_RECHAZO, SolicitudCliente } from '../../data-access/solicitud-model';
import { SolicitudService } from '../../data-access/solicitud-service';

/**
 * Rechazo de una solicitud con motivo, dentro de su tarjeta (como el formulario de devolución).
 * Validación igual a RechazoSolicitudDTO: entre 5 y 300 caracteres sin contar los espacios de los extremos.
 * Emite rechazada (con la respuesta) o fallida (quien lo usa recarga: otra persona pudo resolverla).
 */
@Component({
  selector: 'app-formulario-rechazo',
  imports: [FormField],
  templateUrl: './formulario-rechazo.html',
  styleUrl: './formulario-rechazo.css',
})
export class FormularioRechazo {
  private readonly servicio = inject(SolicitudService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialogos = inject(Dialogos);

  readonly solicitud = input.required<SolicitudCliente>();
  readonly rechazada = output<SolicitudCliente>();
  readonly cancelada = output<void>();
  readonly fallida = output<void>();

  protected readonly minMotivo = MIN_MOTIVO_RECHAZO;
  protected readonly maxMotivo = MAX_MOTIVO_RECHAZO;

  protected readonly procesando = signal(false);
  private readonly datos = signal({ motivo: '' });
  protected readonly f = form(this.datos);

  protected readonly largoMotivo = computed(() => this.datos().motivo.trim().length);
  /** El error de largo se muestra recién cuando se empezó a escribir. */
  protected readonly errorMotivo = computed(() => {
    const largo = this.largoMotivo();
    return (largo > 0 && largo < MIN_MOTIVO_RECHAZO) || largo > MAX_MOTIVO_RECHAZO;
  });
  protected readonly valido = computed(
    () => this.largoMotivo() >= MIN_MOTIVO_RECHAZO && this.largoMotivo() <= MAX_MOTIVO_RECHAZO,
  );

  protected descartar(): void {
    this.cancelada.emit();
  }

  protected confirmar(): void {
    if (!this.valido() || this.procesando()) return;
    this.procesando.set(true);
    this.servicio.rechazar(this.solicitud().publicId, this.datos().motivo.trim()).subscribe({
      next: (respuesta) => {
        this.procesando.set(false);
        this.snackBar.open('Solicitud rechazada. Le avisamos al cliente por mail.', 'Cerrar', { duration: 5000 });
        this.rechazada.emit(respuesta);
      },
      error: (e: HttpErrorResponse) => {
        this.procesando.set(false);
        void this.dialogos.avisar(
          'error',
          'No se pudo rechazar la solicitud',
          mensajeAmigable(e, 'Ocurrió un error inesperado. Intentá de nuevo'),
        );
        this.fallida.emit();
      },
    });
  }
}
