import { Component, computed, input, output } from '@angular/core';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Pedido } from '../../data-access/pedido-model';
import { LineaSeleccion } from '../selector-productos/selector-productos';

/** Una línea de la cuenta. `clave` es el publicId del detalle (pedido) o del producto (selección). */
export interface LineaResumen {
  clave: string;
  producto: string;
  cantidad: number;
  precioUnitario: number;
}

export const lineasDePedido = (pedido: Pedido): LineaResumen[] =>
  pedido.detalles.map((d) => ({
    clave: d.publicId,
    producto: d.producto.nombre,
    cantidad: d.cantidad,
    precioUnitario: d.precio,
  }));

export const lineasDeSeleccion = (seleccion: readonly LineaSeleccion[]): LineaResumen[] =>
  seleccion.map((l) => ({
    clave: l.producto.publicId,
    producto: l.producto.nombre,
    cantidad: l.cantidad,
    precioUnitario: l.producto.precio,
  }));

/** Suma de las líneas, redondeada a centavos. Es una estimación: el total real lo da el backend. */
export const totalDeLineas = (lineas: readonly LineaResumen[]): number =>
  Math.round(lineas.reduce((suma, l) => suma + l.cantidad * l.precioUnitario, 0) * 100) / 100;

/**
 * Resumen de una cuenta: líneas, subtotales y total. Con `total` usa el del backend (pedido.total);
 * sin él, suma las líneas. `editable` muestra "Quitar" en cada línea (mesa abierta) y emite su clave.
 */
@Component({
  selector: 'app-resumen-cuenta',
  templateUrl: './resumen-cuenta.html',
  styleUrl: './resumen-cuenta.css',
})
export class ResumenCuenta {
  readonly lineas = input.required<readonly LineaResumen[]>();
  readonly total = input<number | null>(null);
  readonly editable = input(false);
  /** Clave de la línea que se está quitando: deshabilita su botón. */
  readonly quitando = input<string | null>(null);
  readonly quitar = output<string>();

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly totalMostrado = computed(() => this.total() ?? totalDeLineas(this.lineas()));
}
