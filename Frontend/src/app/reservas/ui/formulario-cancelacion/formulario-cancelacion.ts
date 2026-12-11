import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensajeAmigable } from '../../../core/utils/errores';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { MAX_COMENTARIO_CANCELACION, Reserva } from '../../data-access/reserva-model';
import { ReservaService } from '../../data-access/reserva-service';

/**
 * Pedido del cliente para cancelar una reserva pagada, dentro de su tarjeta (ADR 0017). El comentario es opcional.
 * Si la cancelación deja cocheras sin carpa ni sombrilla, lo avisa antes de enviar.
 * Emite enviada o fallida: en los dos casos quien lo usa recarga, porque la reserva pudo haber cambiado.
 */
@Component({
  selector: 'app-formulario-cancelacion',
  imports: [FormField],
  templateUrl: './formulario-cancelacion.html',
  styleUrl: './formulario-cancelacion.css',
})
export class FormularioCancelacion {
  private readonly servicio = inject(ReservaService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialogos = inject(Dialogos);

  readonly reserva = input.required<Reserva>();
  /** Cocheras que se cancelan junto con la reserva. */
  readonly cocheras = input<Reserva[]>([]);
  readonly enviada = output<void>();
  readonly descartada = output<void>();
  readonly fallida = output<void>();

  protected readonly maxComentario = MAX_COMENTARIO_CANCELACION;
  protected readonly formatoPrecio = formatoPrecio;

  protected readonly procesando = signal(false);
  private readonly datos = signal({ comentario: '' });
  protected readonly f = form(this.datos);

  protected readonly largo = computed(() => this.datos().comentario.trim().length);
  protected readonly excedido = computed(() => this.largo() > MAX_COMENTARIO_CANCELACION);

  protected readonly nombresCocheras = computed(() =>
    this.cocheras()
      .flatMap((c) => c.recursosDetalle.map((r) => r.nombre))
      .join(', '),
  );
  /** Lo pagado por la reserva y por las cocheras que se cancelan con ella. */
  protected readonly montoADevolver = computed(() =>
    [this.reserva(), ...this.cocheras()].reduce((suma, r) => suma + (r.cobro?.monto ?? 0), 0),
  );

  protected enviar(): void {
    if (this.excedido() || this.procesando()) return;
    this.procesando.set(true);
    this.servicio
      .solicitarCancelacion(this.reserva().publicId, {
        comentario: this.datos().comentario.trim() || null,
        cancelarCocherasAsociadas: this.cocheras().length > 0,
      })
      .subscribe({
        next: () => {
          this.procesando.set(false);
          this.snackBar.open('Solicitud enviada. Te avisamos por mail cuando la revisen.', 'Cerrar', { duration: 5000 });
          this.enviada.emit();
        },
        error: (e: HttpErrorResponse) => {
          this.procesando.set(false);
          void this.dialogos.avisar(
            'error',
            'No se pudo enviar la solicitud',
            mensajeAmigable(e, 'Ocurrió un error inesperado. Intentá de nuevo'),
          );
          this.fallida.emit();
        },
      });
  }
}
