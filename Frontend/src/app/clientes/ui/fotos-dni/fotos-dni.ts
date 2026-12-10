import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { firstValueFrom } from 'rxjs';
import { mensajeAmigable } from '../../../core/utils/errores';
import { ETIQUETA_LADO_DNI, LadoDni, SolicitudCliente } from '../../data-access/solicitud-model';
import { SolicitudService } from '../../data-access/solicitud-service';
import { FotoDniDialog, FotoDniDialogData } from '../foto-dni-dialog/foto-dni-dialog';

/** Tiempo que las fotos quedan en memoria del navegador antes de descartarlas: después hay que volver a pedirlas. */
export const DURACION_FOTOS_DNI_MS = 5 * 60 * 1000;

const LADOS: LadoDni[] = ['FRENTE', 'DORSO'];

/**
 * Fotos del DNI de un cambio pendiente (G.3), solo para ADMIN, GERENTE y ADMINISTRACION.
 *
 * No hay URL pública: se piden a demanda con el JWT y se muestran con una URL local (blob:) que solo existe
 * en esta pestaña. Se revocan al salir de la pantalla o a los 5 minutos, lo que pase primero.
 */
@Component({
  selector: 'app-fotos-dni',
  imports: [MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './fotos-dni.html',
  styleUrl: './fotos-dni.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FotosDni {
  private readonly servicio = inject(SolicitudService);
  private readonly dialog = inject(MatDialog);

  readonly solicitud = input.required<SolicitudCliente>();

  protected readonly lados = LADOS;
  protected readonly etiquetaLado = ETIQUETA_LADO_DNI;
  protected readonly urls = signal<Record<LadoDni, string> | null>(null);
  protected readonly cargando = signal(false);
  protected readonly error = signal('');

  private vencimiento: ReturnType<typeof setTimeout> | null = null;

  constructor() {
    inject(DestroyRef).onDestroy(() => this.descartar());
  }

  protected async ver(): Promise<void> {
    if (this.cargando()) return;
    const id = this.solicitud().publicId;
    this.cargando.set(true);
    this.error.set('');
    try {
      const [frente, dorso] = await Promise.all(LADOS.map((lado) => firstValueFrom(this.servicio.foto(id, lado))));
      this.descartar();
      this.urls.set({ FRENTE: URL.createObjectURL(frente), DORSO: URL.createObjectURL(dorso) });
      this.vencimiento = setTimeout(() => this.descartar(), DURACION_FOTOS_DNI_MS);
    } catch (e) {
      this.error.set(
        e instanceof HttpErrorResponse && e.status === 404
          ? 'Las fotos ya no están: la solicitud se resolvió. Actualizá el listado.'
          : e instanceof HttpErrorResponse
            ? mensajeAmigable(e, 'No se pudieron cargar las fotos.')
            : 'No se pudieron cargar las fotos.',
      );
    } finally {
      this.cargando.set(false);
    }
  }

  protected ampliar(lado: LadoDni): void {
    const url = this.urls()?.[lado];
    if (!url) return;
    const s = this.solicitud();
    this.dialog.open<FotoDniDialog, FotoDniDialogData>(FotoDniDialog, {
      data: {
        url,
        titulo: `DNI · ${ETIQUETA_LADO_DNI[lado]}`,
        alt: `${ETIQUETA_LADO_DNI[lado]} del DNI que envió ${s.clienteNombre} ${s.clienteApellido}`,
      },
      width: '56rem',
      maxWidth: '95vw',
      height: '85vh',
    });
  }

  /** Revoca las URLs locales: el navegador libera las fotos. */
  protected descartar(): void {
    if (this.vencimiento) clearTimeout(this.vencimiento);
    this.vencimiento = null;
    const actuales = this.urls();
    if (actuales) LADOS.forEach((lado) => URL.revokeObjectURL(actuales[lado]));
    this.urls.set(null);
  }
}
