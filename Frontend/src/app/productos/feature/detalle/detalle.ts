import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom, map } from 'rxjs';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ROLES } from '../../../auth/data-access/roles.constants';
import { mensajeAmigable } from '../../../core/utils/errores';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { ETIQUETA_CATEGORIA, formatoPrecio, resumenProducto } from '../../data-access/producto-etiquetas';
import { Producto, ProductoRequest } from '../../data-access/producto-model';
import { ProductoService } from '../../data-access/producto-service';
import { ProductoForm, ProductoFormModelo } from '../../ui/producto-form/producto-form';

@Component({
  imports: [RouterLink, ProductoForm],
  selector: 'app-detalle',
  styleUrl: './detalle.css',
  templateUrl: './detalle.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Detalle {
  private readonly auth = inject(AuthClient);
  private readonly productoService = inject(ProductoService);
  private readonly dialogos = inject(Dialogos);
  private readonly publicId = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  protected readonly etiquetaCategoria = ETIQUETA_CATEGORIA;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly puedeGestionar = computed(() => {
    const roles = this.auth.roles();
    return roles.includes(ROLES.ADMIN) || roles.includes(ROLES.GERENTE);
  });

  protected readonly actualizandoDisponibilidad = signal(false);

  // Datos con los que se abre el formulario de edición; null = no se está editando
  protected readonly edicion = signal<ProductoFormModelo | null>(null);

  protected readonly actualizar = (producto: ProductoRequest) =>
    this.productoService.actualizar(this.publicId, producto);

  protected readonly producto = rxResource({
    stream: () =>
      this.puedeGestionar()
        ? this.productoService.obtener(this.publicId)
        : this.productoService.disponibles().pipe(
            map((productos) => {
              const producto = productos.find((item) => item.publicId === this.publicId);
              if (!producto) {
                throw new Error('El producto no está disponible.');
              }
              return producto;
            }),
          ),
  });

  protected editar(): void {
    if (!this.puedeGestionar() || !this.producto.hasValue()) return;
    const producto = this.producto.value();

    this.edicion.set({
      nombre: producto.nombre,
      precio: producto.precio,
      categoria: producto.categoria,
      productoDisponible: producto.productoDisponible,
    });
  }

  protected cancelarEdicion(): void {
    this.edicion.set(null);
  }

  // El aviso va antes de cerrar el formulario: si la página se achica con el diálogo abierto,
  // en el celular el fondo queda desacomodado hasta cerrarlo
  protected async alGuardar(actualizado: Producto): Promise<void> {
    await this.dialogos.avisar('exito', 'Producto actualizado', resumenProducto(actualizado, 'se actualizó correctamente.'));
    this.edicion.set(null);
    this.producto.reload();
  }

  protected async cambiarDisponibilidad(disponible: boolean): Promise<void> {
    if (!this.puedeGestionar()) return;

    this.actualizandoDisponibilidad.set(true);

    try {
      await firstValueFrom(
        disponible
          ? this.productoService.reactivar(this.publicId)
          : this.productoService.borrar(this.publicId),
      );
      this.producto.reload();
    } catch (error) {
      const porDefecto = 'No se pudo cambiar la disponibilidad del producto. Intentá nuevamente.';
      void this.dialogos.avisar(
        'error',
        'No se pudo cambiar la disponibilidad',
        error instanceof HttpErrorResponse ? mensajeAmigable(error, porDefecto) : porDefecto,
      );
    } finally {
      this.actualizandoDisponibilidad.set(false);
    }
  }
}
