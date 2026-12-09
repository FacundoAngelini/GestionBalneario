import { EstadoPedido } from '../../pedidos/data-access/pedido-model';
import { ReservaEstado } from '../../reservas/data-access/reserva-model';

/** Ruta por la que volvió el cliente. Solo cambia el texto de espera, nunca el resultado. */
export type RetornoMercadoPago = 'exitoso' | 'fallido' | 'pendiente';

/** Qué se pagó: llega en ?tipo= (MercadoPagoService.OperacionPago del backend). */
export type TipoOperacionPago = 'reserva' | 'pedido';

/** Estado común de una reserva o un pedido, según lo que dice el backend. */
export type EstadoOperacionPago = 'confirmado' | 'pendiente' | 'no-completado';

export interface OperacionPago {
  tipo: TipoOperacionPago;
  publicId: string;
  estado: EstadoOperacionPago;
  total: number | null;
}

export const ESTADO_PAGO_RESERVA: Record<ReservaEstado, EstadoOperacionPago> = {
  PENDIENTE: 'pendiente',
  CONFIRMADA: 'confirmado',
  FINALIZADA: 'confirmado',
  CANCELADA: 'no-completado',
  RECHAZADA: 'no-completado',
  VENCIDA: 'no-completado',
};

export const ESTADO_PAGO_PEDIDO: Record<EstadoPedido, EstadoOperacionPago> = {
  PENDIENTE_PAGO: 'pendiente',
  CONFIRMADO: 'confirmado',
  PREPARANDO: 'confirmado',
  ENTREGADO: 'confirmado',
  CANCELADO: 'no-completado',
};

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function esTipoOperacion(valor: string | null): valor is TipoOperacionPago {
  return valor === 'reserva' || valor === 'pedido';
}

export function esPublicId(valor: string | null): valor is string {
  return valor !== null && UUID.test(valor);
}
