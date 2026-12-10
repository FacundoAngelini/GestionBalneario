import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { ZoomImagen } from '../../../shared/zoom-imagen/zoom-imagen';

export interface FotoDniDialogData {
  /** URL local (blob:) armada por FotosDni; la revoca quien la creó. */
  url: string;
  titulo: string;
  alt: string;
}

/** Una foto del DNI ampliada, con zoom, para revisar un cambio de DNI (G.3). Sin descarga. */
@Component({
  selector: 'app-foto-dni-dialog',
  imports: [MatButtonModule, MatDialogModule, MatIconModule, ZoomImagen],
  templateUrl: './foto-dni-dialog.html',
  styleUrl: './foto-dni-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FotoDniDialog {
  protected readonly datos = inject<FotoDniDialogData>(MAT_DIALOG_DATA);
}
