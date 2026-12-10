import { Component, computed, input, model, signal } from '@angular/core';
import { formatoPrecio } from '../../../core/utils/moneda';
import { ETIQUETA_CATEGORIA } from '../../../productos/data-access/producto-etiquetas';
import { CategoriaProducto, Producto } from '../../../productos/data-access/producto-model';
import { DetallePedidoRequest } from '../../data-access/pedido-model';

/** Un producto elegido y cuántos. */
export interface LineaSeleccion {
  producto: Producto;
  cantidad: number;
}

/** Lo elegido, como lo pide el backend (pedidos de PedidoLugarDTO). */
export const aDetallesRequest = (seleccion: readonly LineaSeleccion[]): DetallePedidoRequest[] =>
  seleccion.map((l) => ({ productoId: l.producto.publicId, cantidad: l.cantidad }));

type FiltroCategoria = 'TODAS' | CategoriaProducto;

// Orden de las categorías: el de ETIQUETA_CATEGORIA (desayuno a tragos)
const ORDEN_CATEGORIAS = Object.keys(ETIQUETA_CATEGORIA) as CategoriaProducto[];

/**
 * Elegir productos por categoría y sumar o restar cantidades. Recibe la lista: cada pantalla elige el
 * endpoint (`ProductoService.disponibles()` el cliente, `ProductoService.listar()` el personal).
 * Los productos no disponibles se ven como "Agotado" y no se pueden sumar.
 * Uso: <app-selector-productos [productos]="lista()" [(seleccion)]="seleccion" />
 */
@Component({
  selector: 'app-selector-productos',
  templateUrl: './selector-productos.html',
  styleUrl: './selector-productos.css',
})
export class SelectorProductos {
  readonly productos = input.required<readonly Producto[]>();
  readonly seleccion = model<LineaSeleccion[]>([]);
  readonly deshabilitado = input(false);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly etiquetaCategoria = ETIQUETA_CATEGORIA;
  protected readonly categoria = signal<FiltroCategoria>('TODAS');

  /** Solo las categorías que tienen productos, en orden. */
  protected readonly categorias = computed(() => {
    const presentes = new Set(this.productos().map((p) => p.categoria));
    return ORDEN_CATEGORIAS.filter((c) => presentes.has(c));
  });

  /** Grupos por categoría, cada uno ordenado por nombre. */
  protected readonly grupos = computed(() => {
    const elegida = this.categoria();
    return this.categorias()
      .filter((c) => elegida === 'TODAS' || c === elegida)
      .map((c) => ({
        categoria: c,
        productos: this.productos()
          .filter((p) => p.categoria === c)
          .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')),
      }));
  });

  protected readonly cantidadTotal = computed(() =>
    this.seleccion().reduce((suma, l) => suma + l.cantidad, 0),
  );

  protected cantidadDe(producto: Producto): number {
    return this.seleccion().find((l) => l.producto.publicId === producto.publicId)?.cantidad ?? 0;
  }

  protected sumar(producto: Producto): void {
    if (!producto.productoDisponible || this.deshabilitado()) return;
    this.cambiar(producto, 1);
  }

  protected restar(producto: Producto): void {
    if (this.deshabilitado()) return;
    this.cambiar(producto, -1);
  }

  private cambiar(producto: Producto, delta: number): void {
    const actual = this.cantidadDe(producto);
    const nueva = actual + delta;
    if (nueva < 0) return;
    this.seleccion.update((lista) => {
      if (nueva === 0) return lista.filter((l) => l.producto.publicId !== producto.publicId);
      if (actual === 0) return [...lista, { producto, cantidad: nueva }];
      return lista.map((l) => (l.producto.publicId === producto.publicId ? { ...l, cantidad: nueva } : l));
    });
  }
}
