import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { form, FormField, validate } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { firstValueFrom } from 'rxjs';
import { formatoFechaHora } from '../../../core/utils/fechas';
import { mensajeAmigable } from '../../../core/utils/errores';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { SubirImagen } from '../../../shared/subir-imagen/subir-imagen';
import { GestionMapa } from '../../../mapa/ui/gestion-mapa/gestion-mapa';
import { ImagenGaleria, MAX_DESCRIPCION_GALERIA, MAX_IMAGENES_GALERIA } from '../../data-access/galeria-model';
import { GaleriaService } from '../../data-access/galeria-service';

@Component({
  selector: 'app-gestion-galeria',
  imports: [FormField, GestionMapa, MatButtonModule, MatIconModule, MatInputModule, MatProgressSpinnerModule, SubirImagen],
  templateUrl: './gestion-galeria.html',
  styleUrl: './gestion-galeria.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GestionGaleria {
  private readonly galeriaService = inject(GaleriaService);
  private readonly dialogos = inject(Dialogos);

  protected readonly maxImagenes = MAX_IMAGENES_GALERIA;
  protected readonly maxDescripcion = MAX_DESCRIPCION_GALERIA;
  protected readonly formatoFechaHora = formatoFechaHora;

  protected readonly imagenes = signal<ImagenGaleria[] | null>(null); // null = todavía no cargó
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');
  protected readonly procesando = signal<string | null>(null); // publicId de la imagen en trámite

  protected readonly llena = computed(() => (this.imagenes()?.length ?? 0) >= MAX_IMAGENES_GALERIA);

  // Descripción opcional: el backend recorta los espacios de las puntas y admite hasta 150 caracteres
  protected readonly datos = signal({ descripcion: '' });
  protected readonly f = form(this.datos, (d) => {
    validate(d.descripcion, ({ value }) =>
      value().trim().length > MAX_DESCRIPCION_GALERIA
        ? { kind: 'maxLength', message: `La descripción no puede superar los ${MAX_DESCRIPCION_GALERIA} caracteres.` }
        : undefined,
    );
  });
  protected readonly largoDescripcion = computed(() => this.datos().descripcion.trim().length);

  protected readonly subir = (archivo: File) =>
    this.galeriaService.subir(archivo, this.datos().descripcion.trim());

  constructor() {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.errorCarga.set('');
    this.galeriaService.listar().subscribe({
      next: (lista) => {
        this.imagenes.set(lista);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorCarga.set(mensajeAmigable(e, 'No se pudo cargar la galería. Intentá de nuevo.'));
      },
    });
  }

  protected async alSubir(imagen: ImagenGaleria): Promise<void> {
    this.datos.set({ descripcion: '' });
    this.f().reset();
    this.cargar();
    await this.dialogos.avisar(
      'exito',
      'Imagen agregada',
      imagen.portada ? 'La imagen se agregó a la galería como portada.' : 'La imagen se agregó a la galería.',
    );
  }

  protected async marcarPortada(imagen: ImagenGaleria): Promise<void> {
    await this.ejecutar(
      imagen,
      () => firstValueFrom(this.galeriaService.marcarPortada(imagen.publicId)),
      'No se pudo cambiar la portada',
    );
  }

  protected async quitar(imagen: ImagenGaleria): Promise<void> {
    const mensaje = imagen.portada
      ? '¿Querés quitar esta imagen de la galería? Es la portada: la portada pasa a la imagen más antigua.'
      : '¿Querés quitar esta imagen de la galería?';
    const confirmado = await this.dialogos.confirmar('Quitar imagen', mensaje, 'Quitar imagen');
    if (!confirmado) return;

    await this.ejecutar(
      imagen,
      () => firstValueFrom(this.galeriaService.quitar(imagen.publicId)),
      'No se pudo quitar la imagen',
    );
  }

  protected textoAlternativo(imagen: ImagenGaleria, indice: number): string {
    return imagen.descripcion || `Imagen ${indice + 1} de la galería`;
  }

  private async ejecutar(imagen: ImagenGaleria, accion: () => Promise<unknown>, tituloError: string): Promise<void> {
    if (this.procesando()) return;
    this.procesando.set(imagen.publicId);
    try {
      await accion();
      this.cargar();
    } catch (e) {
      const porDefecto = 'Ocurrió un error. Intentá nuevamente.';
      void this.dialogos.avisar(
        'error',
        tituloError,
        e instanceof HttpErrorResponse ? mensajeAmigable(e, porDefecto) : porDefecto,
      );
    } finally {
      this.procesando.set(null);
    }
  }
}
