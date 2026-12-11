import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import {
  disabled,
  FieldTree,
  form,
  FormField,
  FormRoot,
  TreeValidationResult,
  validate,
} from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import { contraseniaSegura, noBlanco } from '../../../core/validators/validadores';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { UsuarioClient } from '../../data-access/usuarios.client';
import { OjoContrasenia } from '../../../shared/ojo-contrasenia/ojo-contrasenia';

interface CambiarContraseniaForm {
  contraseniaActual: string;
  nuevaContrasenia: string;
  confirmacion: string;
}

@Component({
  selector: 'app-cambiar-contrasenia',
  imports: [FormRoot, FormField, MatInputModule, MatButtonModule, MatIconModule, MatProgressSpinnerModule, OjoContrasenia],
  templateUrl: './cambiar-contrasenia.html',
  styleUrl: './perfil-form.css',
})
export class CambiarContrasenia {
  private readonly usuarioClient = inject(UsuarioClient);
  private readonly auth = inject(AuthClient);
  private readonly router = inject(Router);
  private readonly dialogos = inject(Dialogos);

  readonly cancelada = output<void>();


  private readonly modelo = signal<CambiarContraseniaForm>({
    contraseniaActual: '',
    nuevaContrasenia: '',
    confirmacion: '',
  });

  protected readonly formulario = form(
    this.modelo,
    (campos) => {
      noBlanco(campos.contraseniaActual, 'Ingresá tu contraseña actual');

      contraseniaSegura(campos.nuevaContrasenia);
      validate(campos.nuevaContrasenia, ({ value, valueOf }) =>
        value() !== '' && value() === valueOf(campos.contraseniaActual)
          ? { kind: 'igual', message: 'La nueva contraseña debe ser distinta de la actual' }
          : undefined,
      );

      noBlanco(campos.confirmacion, 'Repetí la nueva contraseña');
      validate(campos.confirmacion, ({ value, valueOf }) =>
        value() !== '' && value() !== valueOf(campos.nuevaContrasenia)
          ? { kind: 'noCoincide', message: 'Las contraseñas no coinciden' }
          : undefined,
      );

      disabled(campos, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campos) => {
          const confirmado = await this.dialogos.confirmar(
            'Cambiar contraseña',
            '¿Querés cambiar tu contraseña? Vamos a verificar tu contraseña actual antes de guardar la nueva y, al confirmar, se cierran todas tus sesiones: vas a tener que ingresar de nuevo.',
            'Cambiar contraseña',
          );
          if (!confirmado) return undefined;

          try {
            const { contraseniaActual, nuevaContrasenia } = campos().value();
          await firstValueFrom(
         this.usuarioClient.cambiarContrasenia({ contraseniaActual, nuevaContrasenia }),
        );
          } catch (error) {
            return await this.manejarError(error, campos);
          }

          // el backend ya cortó las sesiones de la cuenta, incluida esta: no hace falta llamar al logout
          this.auth.limpiarSesion();
          await this.dialogos.avisar(
            'exito',
            'Contraseña actualizada',
            'Tu contraseña se cambió correctamente. Por seguridad cerramos tus sesiones: ingresá de nuevo con la contraseña nueva.',
          );
          await this.router.navigateByUrl(`/${ROUTE_SEGMENTS.auth}/${ROUTE_SEGMENTS.login}`);
          return undefined;
        },
      },
    },
  );

  private async manejarError(error: unknown, campos: FieldTree<CambiarContraseniaForm>): Promise<TreeValidationResult> {
    const mensaje = error instanceof HttpErrorResponse ? String(error.error?.message ?? '') : '';
    const estado = error instanceof HttpErrorResponse ? error.status : -1;

    if (estado === 400 && mensaje.includes('es incorrecta')) {
      return [{ fieldTree: campos.contraseniaActual, kind: 'servidor', message: 'La contraseña actual es incorrecta' }];
    }

    await this.dialogos.avisar(
      'error',
      'No se pudo cambiar la contraseña',
      estado === 0
        ? 'No se pudo conectar con el servidor. Revisá tu conexión e intentá de nuevo.'
        : estado === 400
          ? 'Revisá los datos ingresados e intentá de nuevo.'
          : estado === 403
            ? 'No tenés permiso para cambiar esta contraseña.'
            : 'Ocurrió un error inesperado. Intentá de nuevo en unos minutos.',
    );
    return undefined;
  }
}