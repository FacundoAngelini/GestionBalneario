import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  inject,
  input,
  OnDestroy,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { firstValueFrom, Observable } from 'rxjs';
import { TIPOS_IMAGEN_ACEPTADOS } from '../../core/constants/imagenes.constants';
import { mensajeAmigable } from '../../core/utils/errores';
import { validarImagen } from '../../core/utils/imagenes';
import { Dialogos } from '../mensaje-dialog/dialogos';

let siguienteId = 0;

/**
 * Elige, valida y sube una imagen. La subida la hace la función `subir` que recibe
 * (el JWT lo agrega el interceptor). Los errores de validación se muestran acá;
 * los del backend, en el diálogo de mensajes.
 */
@Component({
  selector: 'app-subir-imagen',
  imports: [MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './subir-imagen.html',
  styleUrl: './subir-imagen.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SubirImagen<T> implements OnDestroy {
  private readonly dialogos = inject(Dialogos);

  /** Llamada al backend que sube el archivo. */
  readonly subir = input.required<(archivo: File) => Observable<T>>();
  /** URL de la imagen guardada, si hay una. */
  readonly imagenActual = input<string | null | undefined>(null);
  readonly textoAlternativo = input('Imagen actual');
  readonly etiqueta = input('Imagen');
  readonly textoBoton = input('Subir imagen');
  readonly tituloError = input('No se pudo subir la imagen');
  readonly deshabilitado = input(false);

  readonly subida = output<T>();

  protected readonly id = `subir-imagen-${siguienteId++}`;
  protected readonly tiposAceptados = TIPOS_IMAGEN_ACEPTADOS;

  protected readonly archivo = signal<File | null>(null);
  protected readonly vistaPrevia = signal<string | null>(null);
  protected readonly error = signal('');
  protected readonly validando = signal(false);
  protected readonly subiendo = signal(false);

  private readonly selector = viewChild.required<ElementRef<HTMLInputElement>>('selector');

  protected abrirSelector(): void {
    this.selector().nativeElement.click();
  }

  protected async alElegir(evento: Event): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const elegido = entrada.files?.[0] ?? null;
    // Se limpia para que elegir el mismo archivo otra vez vuelva a disparar el cambio
    entrada.value = '';
    if (!elegido) return;

    this.limpiarSeleccion();
    this.validando.set(true);
    const error = await validarImagen(elegido);
    this.validando.set(false);

    if (error) {
      this.error.set(error);
      return;
    }
    this.archivo.set(elegido);
    this.vistaPrevia.set(URL.createObjectURL(elegido));
  }

  protected cancelar(): void {
    this.limpiarSeleccion();
  }

  protected async confirmarSubida(): Promise<void> {
    const archivo = this.archivo();
    if (!archivo || this.subiendo() || this.deshabilitado()) return;

    this.subiendo.set(true);
    try {
      const resultado = await firstValueFrom(this.subir()(archivo));
      this.limpiarSeleccion();
      this.subida.emit(resultado);
    } catch (e) {
      const porDefecto = 'No se pudo subir la imagen. Intentá nuevamente.';
      void this.dialogos.avisar(
        'error',
        this.tituloError(),
        e instanceof HttpErrorResponse ? mensajeAmigable(e, porDefecto) : porDefecto,
      );
    } finally {
      this.subiendo.set(false);
    }
  }

  ngOnDestroy(): void {
    this.liberarVistaPrevia();
  }

  private limpiarSeleccion(): void {
    this.liberarVistaPrevia();
    this.archivo.set(null);
    this.error.set('');
  }

  private liberarVistaPrevia(): void {
    const url = this.vistaPrevia();
    if (url) URL.revokeObjectURL(url);
    this.vistaPrevia.set(null);
  }
}
