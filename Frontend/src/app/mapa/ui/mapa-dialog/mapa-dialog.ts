import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { ZoomImagen } from '../../../shared/zoom-imagen/zoom-imagen';
import { MapaBalneario } from '../../data-access/mapa-model';

/** Lo que recibe el diálogo: el mapa y si se abre en un celular. */
export interface MapaDialogData {
  mapa: MapaBalneario;
  movil: boolean;
}

/**
 * El mapa en pantalla completa (celular) o en un diálogo amplio (escritorio), con zoom.
 * En el celular arranca ajustado al alto y se recorre hacia los costados.
 */
@Component({
  selector: 'app-mapa-dialog',
  imports: [MatButtonModule, MatDialogModule, MatIconModule, ZoomImagen],
  templateUrl: './mapa-dialog.html',
  styleUrl: './mapa-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MapaDialog {
  private readonly datos = inject<MapaDialogData>(MAT_DIALOG_DATA);
  protected readonly mapa = this.datos.mapa;
  protected readonly movil = this.datos.movil;
  protected readonly textoAlternativo = this.mapa.descripcion || 'Mapa del balneario con los pasillos de carpas';
}
