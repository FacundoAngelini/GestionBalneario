import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { disabled, form, FormField, FormRoot } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ROUTE_SEGMENTS } from '../../core/constants/route-segments.constants';
import { noBlanco } from '../../core/validators/validadores';
import { AuthClient } from '../data-access/auth-client';

/** Mensaje si el backend no manda el suyo: mismo sentido, no revela si la cuenta existe. */
const MENSAJE_GENERICO = 'Si el usuario existe, recibirás un email con las instrucciones.';

/**
 * Pide el mail de recuperación: POST /auth/contrasenia-olvidada.
 * El backend responde lo mismo exista o no el usuario; la pantalla muestra solo ese mensaje.
 */
@Component({
  selector: 'app-olvide-contrasenia',
  imports: [FormRoot, FormField, RouterLink, MatInputModule, MatButtonModule, MatProgressSpinnerModule],
  templateUrl: './auth-olvide-contrasenia.html',
  styleUrl: './auth-form.css',
})
export class OlvideContrasenia {
  private readonly auth = inject(AuthClient);

  protected readonly errorMsg = signal('');
  protected readonly enviado = signal('');
  protected readonly rutaLogin = `/${ROUTE_SEGMENTS.auth}/${ROUTE_SEGMENTS.login}`;
  protected readonly rutaOlvideUsuario = `/${ROUTE_SEGMENTS.auth}/${ROUTE_SEGMENTS.olvideUsuario}`;

  private readonly modelo = signal({ nombreUsuario: '' });

  protected readonly olvideForm = form(
    this.modelo,
    (campos) => {
      noBlanco(campos.nombreUsuario, 'El usuario es obligatorio');
      disabled(campos, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campos) => {
          this.errorMsg.set('');
          try {
            const respuesta = await firstValueFrom(
              this.auth.contraseniaOlvidada(campos().value().nombreUsuario.trim()),
            );
            this.enviado.set(respuesta?.mensaje || MENSAJE_GENERICO);
          } catch (error) {
            this.errorMsg.set(this.mensajeDeError(error));
          }
        },
      },
    },
  );

  private mensajeDeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 429) {
        const segundos = Number(error.headers.get('Retry-After'));
        const minutos = segundos > 0 ? Math.ceil(segundos / 60) : 0;
        return minutos > 0
          ? `Hiciste demasiados pedidos. Probá de nuevo en ${minutos} ${minutos === 1 ? 'minuto' : 'minutos'}.`
          : 'Hiciste demasiados pedidos. Probá de nuevo más tarde.';
      }
      if (error.status === 400) return 'Revisá el usuario ingresado';
      if (error.status === 0) return 'No se pudo conectar con el servidor';
    }
    return 'Ocurrió un error inesperado. Intentá de nuevo';
  }
}
