import { CategoriaProducto, Producto } from './producto-model';

export const ETIQUETA_CATEGORIA: Record<CategoriaProducto, string> = {
  DESAYUNO: 'Desayuno',
  ALMUERZO: 'Almuerzo',
  MERIENDA: 'Merienda',
  CENA: 'Cena',
  COMIDA_CALIENTE: 'Comida caliente',
  COMIDA_FRIA: 'Comida fría',
  ENSALADAS: 'Ensaladas',
  GUARNICION: 'Guarnición',
  POSTRES: 'Postres',
  BEBIDAS_FRIAS: 'Bebidas frías',
  BEBIDAS_CALIENTES: 'Bebidas calientes',
  TRAGOS: 'Tragos',
};

// Opciones del selector de categoría, en el mismo orden que las etiquetas
export const CATEGORIAS = (Object.keys(ETIQUETA_CATEGORIA) as CategoriaProducto[]).map((valor) => ({
  valor,
  etiqueta: ETIQUETA_CATEGORIA[valor],
}));

const formatoPesos = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS' });

export const formatoPrecio = (valor: number) => formatoPesos.format(valor);

// Texto de los avisos de éxito: nombre, categoría y precio de lo que se guardó
export const resumenProducto = (producto: Producto, accion: string) =>
  `"${producto.nombre}" ${accion}\n\n` +
  `Categoría: ${ETIQUETA_CATEGORIA[producto.categoria]}\n` +
  `Precio: ${formatoPrecio(producto.precio)}`;
