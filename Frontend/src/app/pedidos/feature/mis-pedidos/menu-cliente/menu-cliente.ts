import { Component, computed, input, model, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { formatoPrecio } from '../../../../core/utils/moneda';
import { ETIQUETA_CATEGORIA } from '../../../../productos/data-access/producto-etiquetas';
import { CategoriaProducto, Producto } from '../../../../productos/data-access/producto-model';
import { LineaSeleccion } from '../../../ui/selector-productos/selector-productos';

type FiltroCategoria = 'TODAS' | CategoriaProducto;

// Mismo orden de categorías que el selector compartido (desayuno a tragos)
const ORDEN_CATEGORIAS = Object.keys(ETIQUETA_CATEGORIA) as CategoriaProducto[];

/**
 * Menú del cliente (F.6): tarjetas con foto por categoría y botones para sumar o restar.
 * Sin foto, o si la foto no carga, muestra una imagen de reemplazo (no un error).
 * Usa el mismo LineaSeleccion que SelectorProductos, así el carrito y aDetallesRequest sirven igual.
 */
@Component({
  selector: 'app-menu-cliente',
  imports: [MatIconModule],
  templateUrl: './menu-cliente.html',
  styleUrl: './menu-cliente.css',
})
export class MenuCliente {
  readonly productos = input.required<readonly Producto[]>();
  readonly seleccion = model<LineaSeleccion[]>([]);
  readonly deshabilitado = input(false);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly etiquetaCategoria = ETIQUETA_CATEGORIA;
  protected readonly categoria = signal<FiltroCategoria>('TODAS');

  /** publicId de los productos cuya foto no cargó: se muestra el reemplazo. */
  private readonly fotosFallidas = signal<ReadonlySet<string>>(new Set());

  protected readonly categorias = computed(() => {
    const presentes = new Set(this.productos().map((p) => p.categoria));
    return ORDEN_CATEGORIAS.filter((c) => presentes.has(c));
  });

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

  protected tieneFoto(p: Producto): boolean {
    return !!p.fotoUrl && !this.fotosFallidas().has(p.publicId);
  }

  protected fotoFallida(p: Producto): void {
    this.fotosFallidas.update((s) => new Set(s).add(p.publicId));
  }

  protected cantidadDe(p: Producto): number {
    return this.seleccion().find((l) => l.producto.publicId === p.publicId)?.cantidad ?? 0;
  }

  protected sumar(p: Producto): void {
    if (!p.productoDisponible || this.deshabilitado()) return;
    this.cambiar(p, 1);
  }

  protected restar(p: Producto): void {
    if (this.deshabilitado()) return;
    this.cambiar(p, -1);
  }

  private cambiar(p: Producto, delta: number): void {
    const actual = this.cantidadDe(p);
    const nueva = actual + delta;
    if (nueva < 0) return;
    this.seleccion.update((lista) => {
      if (nueva === 0) return lista.filter((l) => l.producto.publicId !== p.publicId);
      if (actual === 0) return [...lista, { producto: p, cantidad: nueva }];
      return lista.map((l) => (l.producto.publicId === p.publicId ? { ...l, cantidad: nueva } : l));
    });
  }
}
