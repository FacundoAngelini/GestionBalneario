import { ChangeDetectionStrategy, Component, inject, viewChild } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { resumenProducto } from '../../data-access/producto-etiquetas';
import { Producto, ProductoRequest } from '../../data-access/producto-model';
import { ProductoService } from '../../data-access/producto-service';
import { ProductoForm } from '../../ui/producto-form/producto-form';

@Component({
  imports: [ProductoForm, RouterLink],
  selector: 'app-cargar-producto',
  styleUrl: './cargar-producto.css',
  templateUrl: './cargar-producto.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CargarProducto {
  private readonly productoService = inject(ProductoService);
  private readonly dialogos = inject(Dialogos);
  private readonly router = inject(Router);

  private readonly formulario = viewChild.required(ProductoForm);

  protected readonly crear = (producto: ProductoRequest) => this.productoService.crear(producto);

  protected async alGuardar(producto: Producto): Promise<void> {
    const eleccion = await this.dialogos.elegir(
      'exito',
      'Producto cargado',
      resumenProducto(producto, 'se agregó al menú.'),
      'Ver producto',
      'Cargar otro',
    );

    if (eleccion === 'principal') {
      await this.router.navigate(['/productos', producto.publicId]);
      return;
    }
    this.formulario().reiniciar();
  }
}
