import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit, signal } from '@angular/core';
import { disabled, form, FormField, FormRoot, validate } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ROUTE_SEGMENTS } from '../../core/constants/route-segments.constants';
import { contraseniaSegura, noBlanco } from '../../core/validators/validadores';
import { OjoContrasenia } from '../../shared/ojo-contrasenia/ojo-contrasenia';
import { AuthClient } from '../data-access/auth-client';

interface RestablecerForm {
  nuevaContrasenia: string;
  confirmacion: string;
}

/**
 * Destino del link del mail de recuperación: /auth/restablecer-contrasenia?token=...
 * Lee el token, lo saca de la barra de direcciones y pide la contraseña nueva.
 */
@Component({
  selector: 'app-restablecer',
  imports: [FormRoot, FormField, RouterLink, MatInputModule, MatButtonModule, MatProgressSpinnerModule, OjoContrasenia],
  templateUrl: './auth-restablecer.html',
  styleUrl: './auth-form.css',
})
export class Restablecer implements OnInit {
  private readonly auth = inject(AuthClient);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly snackBar = inject(MatSnackBar);

  // Se lee una sola vez: después se quita de la URL para que no quede en el historial
  protected readonly token = (this.route.snapshot.queryParamMap.get('token') ?? '').trim();
  protected readonly errorMsg = signal('');
  protected readonly rutaLogin = `/${ROUTE_SEGMENTS.auth}/${ROUTE_SEGMENTS.login}`;

  private readonly modelo = signal<RestablecerForm>({ nuevaContrasenia: '', confirmacion: '' });

  protected readonly restablecerForm = form(
    this.modelo,
    (campos) => {
      contraseniaSegura(campos.nuevaContrasenia);
      noBlanco(campos.confirmacion, 'Repetí la contraseña');
      validate(campos.confirmacion, ({ value, valueOf }) =>
        value() !== '' && value() !== valueOf(campos.nuevaContrasenia)
          ? { kind: 'distinta', message: 'Las contraseñas no coinciden' }
          : undefined,
      );
      disabled(campos, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campos) => {
          this.errorMsg.set('');
          try {
            await firstValueFrom(this.auth.resetearContrasenia(this.token, campos().value().nuevaContrasenia));
            this.snackBar.open('Contraseña actualizada. Ya podés iniciar sesión.', 'Cerrar', { duration: 6000 });
            await this.router.navigateByUrl(this.rutaLogin);
          } catch (error) {
            this.errorMsg.set(this.mensajeDeError(error));
          }
        },
      },
    },
  );

  ngOnInit(): void {
    if (this.route.snapshot.queryParamMap.has('token')) {
      this.router.navigate([], { relativeTo: this.route, queryParams: {}, replaceUrl: true });
    }
  }

  private mensajeDeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      // 400: token inválido, vencido o usado (el backend explica cuál) o contraseña rechazada
      if (error.status === 400) return error.error?.message ?? 'El enlace no es válido. Pedí uno nuevo';
      if (error.status === 0) return 'No se pudo conectar con el servidor';
    }
    return 'Ocurrió un error inesperado. Intentá de nuevo';
  }
}
