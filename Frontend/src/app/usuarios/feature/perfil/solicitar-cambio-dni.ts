import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import {
  disabled,
  FieldTree,
  form,
  FormField,
  FormRoot,
  max,
  maxLength,
  min,
  required,
  TreeValidationResult,
  validate,
} from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { firstValueFrom } from 'rxjs';
import { mensajeAmigable } from '../../../core/utils/errores';
import { ElegirImagen } from '../../../shared/elegir-imagen/elegir-imagen';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import {
  DNI_MAXIMO,
  DNI_MINIMO,
  MAX_COMENTARIO_CAMBIO_DNI,
  SolicitudCambioDni,
} from '../../data-access/usuario-model';
import { UsuarioClient } from '../../data-access/usuarios.client';

interface CambioDniForm {
  dni: number | null;
  comentario: string;
}

/**
 * El cliente pide el cambio de su DNI (G.3): número nuevo, fotos del frente y del dorso y un comentario opcional.
 * Las validaciones son las de SolicitudCambioDniService; las fotos se validan como en ImagenService.
 * Todo viaja en un solo pedido.
 */
@Component({
  selector: 'app-solicitar-cambio-dni',
  imports: [FormRoot, FormField, MatInputModule, MatButtonModule, MatProgressSpinnerModule, ElegirImagen],
  templateUrl: './solicitar-cambio-dni.html',
  styleUrl: './perfil-form.css',
})
export class SolicitarCambioDni {
  private readonly usuarioClient = inject(UsuarioClient);
  private readonly dialogos = inject(Dialogos);

  /** DNI que tiene hoy la cuenta: el nuevo tiene que ser distinto. */
  readonly dniActual = input.required<number>();

  readonly enviada = output<SolicitudCambioDni>();
  readonly cancelado = output<void>();

  protected readonly maxComentario = MAX_COMENTARIO_CAMBIO_DNI;
  protected readonly frente = signal<File | null>(null);
  protected readonly dorso = signal<File | null>(null);

  private readonly modelo = signal<CambioDniForm>({ dni: null, comentario: '' });

  protected readonly formulario = form(
    this.modelo,
    (campos) => {
      required(campos.dni, { message: 'Ingresá el DNI nuevo' });
      min(campos.dni, DNI_MINIMO, { message: 'El DNI debe tener 7 u 8 dígitos' });
      max(campos.dni, DNI_MAXIMO, { message: 'El DNI debe tener 7 u 8 dígitos' });
      validate(campos.dni, ({ value }) =>
        value() !== null && Number(value()) === this.dniActual()
          ? { kind: 'igual', message: 'Ese ya es el DNI de tu cuenta' }
          : undefined,
      );
      maxLength(campos.comentario, MAX_COMENTARIO_CAMBIO_DNI, { message: 'Máximo 300 caracteres' });
      disabled(campos, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campos) => {
          const frente = this.frente();
          const dorso = this.dorso();
          if (!frente || !dorso) return undefined;
          const { dni, comentario } = campos().value();
          try {
            const solicitud = await firstValueFrom(
              this.usuarioClient.solicitarCambioDni({ dni: Number(dni), comentario, frente, dorso }),
            );
            await this.dialogos.avisar(
              'exito',
              'Solicitud enviada',
              'El balneario va a revisar tu pedido y te va a avisar por mail. Las fotos se borran cuando lo resuelvan.',
            );
            this.enviada.emit(solicitud);
            return undefined;
          } catch (error) {
            return this.manejarError(error, campos);
          }
        },
      },
    },
  );

  // Los errores del número van en el campo; el resto, en un modal
  private async manejarError(error: unknown, campos: FieldTree<CambioDniForm>): Promise<TreeValidationResult> {
    const mensaje = error instanceof HttpErrorResponse ? String(error.error?.message ?? '') : '';
    if (error instanceof HttpErrorResponse && /registrado en otra cuenta|ya es el DNI/i.test(mensaje)) {
      return [{ fieldTree: campos.dni, kind: 'servidor', message: mensaje }];
    }
    await this.dialogos.avisar(
      'error',
      'No se pudo enviar la solicitud',
      error instanceof HttpErrorResponse
        ? mensajeAmigable(error, 'Ocurrió un error inesperado. Intentá de nuevo en unos minutos.')
        : 'Ocurrió un error inesperado. Intentá de nuevo en unos minutos.',
    );
    return undefined;
  }
}
