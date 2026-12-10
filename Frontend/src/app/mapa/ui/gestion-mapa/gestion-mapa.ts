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
import { MapaBalneario, MAX_DESCRIPCION_MAPA } from '../../data-access/mapa-model';
import { MapaService } from '../../data-access/mapa-service';

/** Sección de `/galeria` (ADMIN y GERENTE) para subir, reemplazar o quitar el mapa del balneario. */
@Component({
  selector: 'app-gestion-mapa',
  imports: [FormField, MatButtonModule, MatIconModule, MatInputModule, MatProgressSpinnerModule, SubirImagen],
  templateUrl: './gestion-mapa.html',
  styleUrl: './gestion-mapa.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GestionMapa {
  private readonly mapaService = inject(MapaService);
  private readonly dialogos = inject(Dialogos);

  protected readonly maxDescripcion = MAX_DESCRIPCION_MAPA;
  protected readonly formatoFechaHora = formatoFechaHora;

  protected readonly mapa = signal<MapaBalneario | null>(null);
  protected readonly cargado = signal(false);
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');
  protected readonly quitando = signal(false);

  // Descripción opcional: el backend recorta los espacios de las puntas y admite hasta 150 caracteres
  protected readonly datos = signal({ descripcion: '' });
  protected readonly f = form(this.datos, (d) => {
    validate(d.descripcion, ({ value }) =>
      value().trim().length > MAX_DESCRIPCION_MAPA
        ? { kind: 'maxLength', message: `La descripción no puede superar los ${MAX_DESCRIPCION_MAPA} caracteres.` }
        : undefined,
    );
  });
  protected readonly largoDescripcion = computed(() => this.datos().descripcion.trim().length);

  protected readonly subir = (archivo: File) =>
    this.mapaService.reemplazar(archivo, this.datos().descripcion.trim());

  constructor() {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.errorCarga.set('');
    this.mapaService.obtener().subscribe({
      next: (mapa) => {
        this.mapa.set(mapa);
        this.cargado.set(true);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorCarga.set(mensajeAmigable(e, 'No se pudo cargar el mapa. Intentá de nuevo.'));
      },
    });
  }

  protected async alSubir(mapa: MapaBalneario): Promise<void> {
    const habia = this.mapa() !== null;
    this.mapa.set(mapa);
    this.datos.set({ descripcion: '' });
    this.f().reset();
    await this.dialogos.avisar(
      'exito',
      habia ? 'Mapa reemplazado' : 'Mapa agregado',
      'Los clientes lo ven al elegir carpas, sombrillas y cocheras.',
    );
  }

  protected async quitar(): Promise<void> {
    if (this.quitando()) return;
    const confirmado = await this.dialogos.confirmar(
      'Quitar mapa',
      '¿Querés quitar el mapa del balneario? Los clientes dejan de verlo al elegir recursos.',
      'Quitar mapa',
    );
    if (!confirmado) return;

    this.quitando.set(true);
    try {
      await firstValueFrom(this.mapaService.quitar());
      this.mapa.set(null);
    } catch (e) {
      const porDefecto = 'Ocurrió un error. Intentá nuevamente.';
      void this.dialogos.avisar(
        'error',
        'No se pudo quitar el mapa',
        e instanceof HttpErrorResponse ? mensajeAmigable(e, porDefecto) : porDefecto,
      );
    } finally {
      this.quitando.set(false);
    }
  }
}
