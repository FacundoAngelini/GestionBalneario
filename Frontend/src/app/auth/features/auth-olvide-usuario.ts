import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { disabled, email, form, FormField, FormRoot } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ROUTE_SEGMENTS } from '../../core/constants/route-segments.constants';
import { noBlanco } from '../../core/validators/validadores';
import { AuthClient } from '../data-access/auth-client';

/** Mensaje si el backend no manda el suyo: mismo sentido, no revela si la cuenta existe. */
const MENSAJE_GENERICO = 'Si el email está registrado, recibirás un correo con tu nombre de usuario.';

/**
 * Pide el mail con el nombre de usuario: POST /auth/usuario-olvidado.
 * El backend responde lo mismo exista o no el email; la pantalla muestra solo ese mensaje.
 * Validaciones iguales a UsuarioOlvidadoDTO (@NotBlank y @Email).
 */
@Component({
  selector: 'app-olvide-usuario',
  imports: [FormRoot, FormField, RouterLink, MatInputModule, MatButtonModule, MatProgressSpinnerModule],
  templateUrl: './auth-olvide-usuario.html',
  styleUrl: './auth-form.css',
})
export class OlvideUsuario {
  private readonly auth = inject(AuthClient);

  protected readonly errorMsg = signal('');
  protected readonly enviado = signal('');
  protected readonly rutaLogin = `/${ROUTE_SEGMENTS.auth}/${ROUTE_SEGMENTS.login}`;
  protected readonly rutaOlvideContrasenia = `/${ROUTE_SEGMENTS.auth}/${ROUTE_SEGMENTS.olvideContrasenia}`;

  private readonly modelo = signal({ email: '' });

  protected readonly olvideForm = form(
    this.modelo,
    (campos) => {
      noBlanco(campos.email, 'El email no puede estar vacío');
      email(campos.email, { message: 'El email no tiene un formato válido' });
      disabled(campos, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campos) => {
          this.errorMsg.set('');
          try {
            const respuesta = await firstValueFrom(this.auth.usuarioOlvidado(campos().value().email.trim()));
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
      if (error.status === 400) return 'Revisá el email ingresado';
      if (error.status === 0) return 'No se pudo conectar con el servidor';
    }
    return 'Ocurrió un error inesperado. Intentá de nuevo';
  }
}
