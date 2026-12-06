export type CategoriaProducto =
  | 'BEBIDAS_FRIAS'
  | 'BEBIDAS_CALIENTES'
  | 'COMIDA_CALIENTE'
  | 'COMIDA_FRIA'
  | 'ALMUERZO'
  | 'MERIENDA'
  | 'CENA'
  | 'DESAYUNO'
  | 'TRAGOS'
  | 'POSTRES'
  | 'ENSALADAS'
  | 'GUARNICION';

export interface Producto {
  publicId: string;
  nombre: string;
  precio: number;
  categoria: CategoriaProducto;
  productoDisponible: boolean;
  /** URL de la foto en Cloudinary; solo lectura (se cambia con cambiarFoto y quitarFoto). */
  fotoUrl?: string | null;
}

// La disponibilidad solo se manda al crear: al editar el backend la ignora
// (se cambia con dar de baja y reactivar)
export type ProductoRequest = Pick<Producto, 'nombre' | 'precio' | 'categoria'> &
  Partial<Pick<Producto, 'productoDisponible'>>;

export interface FiltrosProducto {
  nombre?: string;
  categoria?: CategoriaProducto;
  disponible?: boolean;
}
