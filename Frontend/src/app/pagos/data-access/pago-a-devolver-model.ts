import { ETIQUETA_METODO_PAGO, MetodoPago } from '../../reservas/data-access/reserva-model';

/** Copia de EEstadoDevolucion del backend. */
export type EstadoDevolucion = 'PENDIENTE' | 'DEVUELTO';

/** Copia de EMotivoDevolucion del backend (Pagos/Entity/Enum/EMotivoDevolucion.java). */
export type MotivoDevolucion =
  | 'SEGUNDO_PAGO'
  | 'MONTO_NO_COINCIDE'
  | 'REFERENCIA_NO_COINCIDE'
  | 'PAGO_TARDIO'
  | 'CANCELACION_PEDIDO_PAGADO'
  | 'COBRO_RESERVA_ANULADO';

export type OrigenDevolucion = 'RESERVA' | 'PEDIDO';

export interface DevolucionRegistrada {
  fecha: string; // YYYY-MM-DD
  monto: number;
  motivo: string;
  registradaPor: string;
  fechaRegistro: string;
}

/** PagoADevolverDTO del backend. */
export interface PagoADevolver {
  publicId: string;
  estado: EstadoDevolucion;
  motivo: MotivoDevolucion;
  detalle: string | null;
  monto: number | null; // null si Mercado Pago no lo informó
  moneda: string | null;
  metodoPago: MetodoPago | null;
  paymentIdMp: string | null; // null en un cobro del mostrador
  fechaRegistro: string;
  origen: OrigenDevolucion | null; // null si la referencia de Mercado Pago no se reconoció
  origenPublicId: string | null;
  clienteNombre: string | null;
  clienteEmail: string | null;
  devolucion: DevolucionRegistrada | null; // null mientras está PENDIENTE
}

/** Body de PUT /pagos/a-devolver/{id}/devolucion. Quién la registra lo toma el backend del token. */
export interface RegistrarDevolucion {
  fecha: string; // YYYY-MM-DD
  monto: number;
  motivo: string;
}

export const ETIQUETA_MOTIVO_DEVOLUCION: Record<MotivoDevolucion, string> = {
  SEGUNDO_PAGO: 'Segundo pago',
  MONTO_NO_COINCIDE: 'El monto no coincide',
  REFERENCIA_NO_COINCIDE: 'Referencia desconocida',
  PAGO_TARDIO: 'Pago tardío',
  CANCELACION_PEDIDO_PAGADO: 'Cancelación de pedido pagado',
  COBRO_RESERVA_ANULADO: 'Cobro de reserva anulado',
};

export const ETIQUETA_ORIGEN: Record<OrigenDevolucion, string> = {
  RESERVA: 'Reserva',
  PEDIDO: 'Pedido',
};

// Mismos límites que RegistrarDevolucionDTO del backend
export const MIN_MOTIVO_DEVOLUCION = 5;
export const MAX_MOTIVO_DEVOLUCION = 500;

/**
 * Dónde se devuelve. Online = tiene id de pago de Mercado Pago (solo lo completa el webhook);
 * el posnet también figura como Mercado Pago, pero sin id, y se devuelve por el mismo medio.
 */
export function dondeSeDevuelve(p: Pick<PagoADevolver, 'paymentIdMp' | 'metodoPago'>): string {
  if (p.paymentIdMp) return `Desde el panel de Mercado Pago (pago ${p.paymentIdMp})`;
  const medio = p.metodoPago === 'MERCADO_PAGO' ? 'Posnet' : p.metodoPago ? ETIQUETA_METODO_PAGO[p.metodoPago] : null;
  return medio ? `Por el mismo medio: ${medio}` : 'Por el mismo medio con que se cobró';
}

/** DevolucionClienteDTO del backend (C.6c): lo que el cliente ve de sus pagos a devolver, sin datos internos. */
export interface DevolucionCliente {
  origen: OrigenDevolucion | null;
  origenPublicId: string | null;
  motivo: MotivoDevolucion;
  estado: EstadoDevolucion;
  monto: number | null;
  moneda: string | null;
  metodoPago: MetodoPago | null;
  online: boolean;
  fechaRegistro: string;
  fechaDevolucion: string | null; // YYYY-MM-DD; null mientras está PENDIENTE
  montoDevuelto: number | null; // null mientras está PENDIENTE
}

/** Motivo en palabras del cliente. */
export const ETIQUETA_MOTIVO_CLIENTE: Record<MotivoDevolucion, string> = {
  SEGUNDO_PAGO: 'Pago duplicado',
  MONTO_NO_COINCIDE: 'El monto no coincidía',
  REFERENCIA_NO_COINCIDE: 'Pago no reconocido',
  PAGO_TARDIO: 'El pago llegó fuera de plazo',
  CANCELACION_PEDIDO_PAGADO: 'Pedido cancelado',
  COBRO_RESERVA_ANULADO: 'Cobro anulado',
};

/** Por dónde vuelve la plata, contado al cliente. */
export function medioDevolucionCliente(d: Pick<DevolucionCliente, 'online'>): string {
  if (d.online) return 'por Mercado Pago';
  return 'en el balneario';
}
