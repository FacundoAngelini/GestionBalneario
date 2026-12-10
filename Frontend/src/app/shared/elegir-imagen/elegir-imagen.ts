import { ChangeDetectionStrategy, Component, ElementRef, input, OnDestroy, output, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { TIPOS_IMAGEN_ACEPTADOS } from '../../core/constants/imagenes.constants';
import { validarImagen } from '../../core/utils/imagenes';

let siguienteId = 0;

/**
 * Elige y valida una imagen sin subirla: emite el archivo para que el formulario lo mande junto con sus otros
 * datos (por ejemplo, las dos fotos del DNI en un solo pedido, G.3). Mismas reglas que `subir-imagen`
 * (JPG, PNG o WEBP por firma, hasta 5 MB) y mismo aspecto: usa sus estilos.
 */
@Component({
  selector: 'app-elegir-imagen',
  imports: [MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './elegir-imagen.html',
  styleUrl: '../subir-imagen/subir-imagen.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ElegirImagen implements OnDestroy {
  readonly etiqueta = input('Imagen');
  readonly ayuda = input('JPG, PNG o WEBP, hasta 5 MB.');
  readonly deshabilitado = input(false);

  /** El archivo elegido y válido, o null al quitarlo. */
  readonly elegida = output<File | null>();

  protected readonly id = `elegir-imagen-${siguienteId++}`;
  protected readonly tiposAceptados = TIPOS_IMAGEN_ACEPTADOS;

  protected readonly archivo = signal<File | null>(null);
  protected readonly vistaPrevia = signal<string | null>(null);
  protected readonly error = signal('');
  protected readonly validando = signal(false);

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

    this.validando.set(true);
    const error = await validarImagen(elegido);
    this.validando.set(false);

    if (error) {
      this.limpiar();
      this.error.set(error);
      this.elegida.emit(null);
      return;
    }
    this.limpiar();
    this.archivo.set(elegido);
    this.vistaPrevia.set(URL.createObjectURL(elegido));
    this.elegida.emit(elegido);
  }

  protected quitar(): void {
    this.limpiar();
    this.elegida.emit(null);
  }

  ngOnDestroy(): void {
    this.liberarVistaPrevia();
  }

  private limpiar(): void {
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
