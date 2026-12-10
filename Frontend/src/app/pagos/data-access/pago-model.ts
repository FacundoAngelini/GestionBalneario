import { ReservaEstado } from '../../reservas/data-access/reserva-model';
import { EstadoPedido } from '../../pedidos/data-access/pedido-model';
import { MetodoPago } from '../../reservas/data-access/reserva-model';
import { PagoADevolver } from './pago-a-devolver-model';

/** Copia de ETipoPago del backend. */
export type TipoPago = 'RESERVA' | 'PEDIDO';

/** Copia de EestadoPago del backend. */
export type EstadoPago = 'PAGADO' | 'PENDIENTE' | 'EN_PROCESO' | 'RECHAZADO' | 'ANULADO';

/** Copia de EFiltroEstadoPago: mezcla el estado del pago con el de su devolución. */
export type FiltroEstadoPago = 'APROBADO' | 'PENDIENTE' | 'A_DEVOLVER' | 'DEVUELTO' | 'ANULADO' | 'RECHAZADO';

/** NINGUNA: sin pagos a devolver; PENDIENTE: falta devolver alguno; DEVUELTO: todos devueltos. */
export type EstadoDevolucionPago = 'NINGUNA' | 'PENDIENTE' | 'DEVUELTO';

/** Copia de EEstadoCocina del backend. */
export type EstadoCocina = 'PENDIENTE' | 'PREPARANDO' | 'LISTO' | 'ENTREGADO';

/** Copia de ETipoPedido del backend. */
export type TipoPedido = 'CARPA' | 'SOMBRILLA' | 'MESA';

/** PagoResumenDTO del backend: una fila del listado. */
export interface PagoResumen {
  publicId: string;
  tipo: TipoPago;
  monto: number;
  descuento: number;
  metodoPago: MetodoPago;
  estadoPago: EstadoPago;
  fechaPago: string; // YYYY-MM-DD
  origenPublicId: string | null;
  clienteNombre: string | null;
  cobradoPor: string | null; // solo en reservas
  estadoDevolucion: EstadoDevolucionPago;
}

/** PaginaDTO del backend. */
export interface Pagina<T> {
  contenido: T[];
  pagina: number; // desde 0
  tamanio: number;
  totalElementos: number;
  totalPaginas: number;
}

/** PagoDetalleDTO del backend. */
export interface PagoDetalle {
  resumen: PagoResumen;
  paymentIdMp: string | null;
  clienteEmail: string | null; // solo para ADMIN y GERENTE
  reserva: {
    publicId: string;
    estado: ReservaEstado;
    fechaInicio: string;
    fechaFin: string;
    montoTotal: number;
    recursos: string[];
  } | null;
  pedido: {
    publicId: string;
    tipoPedido: TipoPedido;
    lugar: string | null;
    estadoPedido: EstadoPedido;
    estadoCocina: EstadoCocina | null;
    fechaCreacion: string | null;
  } | null;
  devoluciones: PagoADevolver[];
}

/** Filtros del listado; vacío = sin filtro. */
export interface FiltrosPagos {
  fechaDesde: string;
  fechaHasta: string;
  tipo: '' | TipoPago;
  metodo: '' | MetodoPago;
  estado: '' | FiltroEstadoPago;
}

export const FILTROS_VACIOS: FiltrosPagos = { fechaDesde: '', fechaHasta: '', tipo: '', metodo: '', estado: '' };

export const TAMANIO_PAGINA = 20;

export const ETIQUETA_TIPO_PAGO: Record<TipoPago, string> = {
  RESERVA: 'Reserva',
  PEDIDO: 'Pedido',
};

export const ETIQUETA_ESTADO_PAGO: Record<EstadoPago, string> = {
  PAGADO: 'Aprobado',
  PENDIENTE: 'Pendiente',
  EN_PROCESO: 'Pendiente',
  RECHAZADO: 'Rechazado',
  ANULADO: 'Anulado',
};

export const CLASE_ESTADO_PAGO: Record<EstadoPago, string> = {
  PAGADO: 'estado--confirmada',
  PENDIENTE: 'estado--pendiente',
  EN_PROCESO: 'estado--pendiente',
  RECHAZADO: 'estado--cerrada',
  ANULADO: 'estado--cerrada',
};

export const FILTROS_ESTADO: { valor: FiltroEstadoPago; etiqueta: string }[] = [
  { valor: 'APROBADO', etiqueta: 'Aprobado' },
  { valor: 'PENDIENTE', etiqueta: 'Pendiente' },
  { valor: 'A_DEVOLVER', etiqueta: 'A devolver' },
  { valor: 'DEVUELTO', etiqueta: 'Devuelto' },
  { valor: 'ANULADO', etiqueta: 'Anulado' },
  { valor: 'RECHAZADO', etiqueta: 'Rechazado' },
];

export const ETIQUETA_ESTADO_PEDIDO: Record<EstadoPedido, string> = {
  PENDIENTE_PAGO: 'Pendiente de pago',
  CONFIRMADO: 'Confirmado',
  PREPARANDO: 'Preparando',
  ENTREGADO: 'Entregado',
  CANCELADO: 'Cancelado',
};

export const ETIQUETA_ESTADO_COCINA: Record<EstadoCocina, string> = {
  PENDIENTE: 'Pendiente',
  PREPARANDO: 'Preparando',
  LISTO: 'Listo',
  ENTREGADO: 'Entregado',
};

export const ETIQUETA_TIPO_PEDIDO: Record<TipoPedido, string> = {
  CARPA: 'Carpa',
  SOMBRILLA: 'Sombrilla',
  MESA: 'Mesa',
};

/** Código corto de la reserva o el pedido: el mismo que usa Gestión de reservas para buscar. */
export function codigoOrigen(publicId: string | null): string {
  return publicId ? publicId.slice(0, 8).toUpperCase() : '—';
}

/** Marca de devolución que acompaña al estado del pago en la tabla; null si no tiene. */
export function marcaDevolucion(p: Pick<PagoResumen, 'estadoDevolucion'>): { texto: string; clase: string } | null {
  if (p.estadoDevolucion === 'PENDIENTE') return { texto: 'A devolver', clase: 'estado--pendiente' };
  if (p.estadoDevolucion === 'DEVUELTO') return { texto: 'Devuelto', clase: 'estado--finalizada' };
  return null;
}

/** Fechas al revés: el backend responde 400, así que no se pide. */
export function rangoFechasInvalido(f: Pick<FiltrosPagos, 'fechaDesde' | 'fechaHasta'>): boolean {
  return !!f.fechaDesde && !!f.fechaHasta && f.fechaDesde > f.fechaHasta;
}
