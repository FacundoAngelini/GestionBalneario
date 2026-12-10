import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthClient } from '../data-access/auth-client';
import { form, FormField, FormRoot, disabled, maxLength } from '@angular/forms/signals';
import { CODIGO_CUENTA_DADA_DE_BAJA, LoginRequest, MAX_COMENTARIO_REACTIVACION } from '../data-access/auth-model';
import { noBlanco } from '../../core/validators/validadores';
import { firstValueFrom } from 'rxjs';
import { ROUTE_SEGMENTS } from '../../core/constants/route-segments.constants';
import { HttpErrorResponse } from '@angular/common/http';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';
import { OjoContrasenia } from '../../shared/ojo-contrasenia/ojo-contrasenia';
import { mensajeAmigable } from '../../core/utils/errores';

/** 429 de LimitadorLogin o LimitadorSolicitudes: cuántos minutos esperar, según Retry-After. */
function demasiadosIntentos(error: HttpErrorResponse, que: 'intentos' | 'pedidos'): string {
  const segundos = Number(error.headers.get('Retry-After'));
  const minutos = segundos > 0 ? Math.ceil(segundos / 60) : 0;
  return minutos > 0
    ? `Hiciste demasiados ${que}. Probá de nuevo en ${minutos} ${minutos === 1 ? 'minuto' : 'minutos'}.`
    : `Hiciste demasiados ${que}. Probá de nuevo más tarde.`;
}

function esCuentaDadaDeBaja(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 403 && error.error?.codigo === CODIGO_CUENTA_DADA_DE_BAJA;
}

@Component({
  selector: 'app-login',
  imports: [FormRoot,
    FormField,
    RouterLink,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    OjoContrasenia],
  templateUrl: './auth-login.html',
  styleUrl: './auth-form.css',
})
export class Login {
  private readonly auth = inject(AuthClient);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly errorMsg = signal('');
   private readonly loginModel = signal<LoginRequest>({ nombreUsuario: '', contrasenia: '' });

  // ---- Solicitud de reactivación (G.2): solo después de un login correcto de una cuenta dada de baja ----
  protected readonly cuentaDeBaja = signal(false);
  protected readonly solicitudEnviada = signal('');
  protected readonly errorSolicitud = signal('');
  protected readonly maxComentario = MAX_COMENTARIO_REACTIVACION;
  private readonly reactivacionModel = signal({ comentario: '' });
  protected readonly largoComentario = computed(() => this.reactivacionModel().comentario.length);

  protected readonly loginForm = form(
    this.loginModel,
    (campos) => {
      noBlanco(campos.nombreUsuario, 'El usuario es obligatorio');
      noBlanco(campos.contrasenia, 'La contraseña es obligatoria');
      disabled(campos, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campo) => {
          this.errorMsg.set('');
          this.cerrarSolicitud();
          try {
            await firstValueFrom(this.auth.login(campo().value()));
            await this.router.navigateByUrl(this.destinoTrasLogin());
          } catch (error) {
            if (esCuentaDadaDeBaja(error)) {
              this.cuentaDeBaja.set(true);
              return;
            }
            this.errorMsg.set(this.mensajeDeError(error));
          }
        },
      },
    },
  );

  /** Manda las mismas credenciales que se usaron para ingresar: la contraseña no sale de este formulario. */
  protected readonly reactivacionForm = form(
    this.reactivacionModel,
    (campos) => {
      maxLength(campos.comentario, MAX_COMENTARIO_REACTIVACION, {
        message: `El comentario puede tener hasta ${MAX_COMENTARIO_REACTIVACION} caracteres`,
      });
      disabled(campos, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campos) => {
          this.errorSolicitud.set('');
          const comentario = campos().value().comentario.trim();
          try {
            const respuesta = await firstValueFrom(
              this.auth.solicitarReactivacion({ ...this.loginModel(), comentario: comentario || null }),
            );
            this.solicitudEnviada.set(respuesta?.mensaje || 'Recibimos tu solicitud. Te vamos a avisar por mail cuando la revisen.');
          } catch (error) {
            this.errorSolicitud.set(this.mensajeDeErrorSolicitud(error));
          }
        },
      },
    },
  );

  protected cerrarSolicitud(): void {
    this.cuentaDeBaja.set(false);
    this.solicitudEnviada.set('');
    this.errorSolicitud.set('');
    this.reactivacionModel.set({ comentario: '' });
  }

  private mensajeDeErrorSolicitud(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 429) return demasiadosIntentos(error, 'pedidos');
      if (error.status === 0) return 'No se pudo conectar con el servidor';
      if (error.status === 401) return 'Usuario o contraseña incorrecta';
      // 409 (ya hay una pendiente) y 422 (límite de rechazos, cuenta activa): el mensaje del backend
      if (error.status === 409 || error.status === 422) {
        return mensajeAmigable(error, 'No se pudo enviar la solicitud');
      }
    }
    return 'Ocurrió un error inesperado. Intentá de nuevo';
  }

  private mensajeDeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 401) return error.error?.message ?? 'Usuario o contraseña incorrecta';
      if (error.status === 429) return demasiadosIntentos(error, 'intentos');
      if (error.status === 0) return 'No se pudo conectar con el servidor';
    }
    return 'Ocurrió un error inesperado. Intentá de nuevo';
  }

    // Vuelve a donde el usuario iba antes de loguearse; si no hay destino válido, al panel
  private destinoTrasLogin(): string {
    const destino = this.route.snapshot.queryParamMap.get('returnUrl');
    // Solo rutas internas, evita redirecciones a sitios ajenos
    if (destino?.startsWith('/') && !destino.startsWith('//')) return destino;
    return `/${ROUTE_SEGMENTS.panel}`;
  }
}