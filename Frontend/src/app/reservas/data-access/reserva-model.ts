import { required, schema, validate } from '@angular/forms/signals';
import { Modalidad, TipoRecurso } from '../../recursos/data-access/recurso-model';

//* Estados de reserva

export type ReservaEstado =
  | 'PENDIENTE'
  | 'CONFIRMADA'
  | 'CANCELADA'
  | 'FINALIZADA'
  | 'RECHAZADA'
  | 'VENCIDA';

export const ESTADOS_ACTIVOS: ReservaEstado[] = ['PENDIENTE', 'CONFIRMADA'];

export const ETIQUETA_ESTADO_RESERVA: Record<ReservaEstado, string> = {
  PENDIENTE: 'Pendiente de pago',
  CONFIRMADA: 'Confirmada',
  CANCELADA: 'Cancelada',
  FINALIZADA: 'Finalizada',
  RECHAZADA: 'Rechazada',
  VENCIDA: 'Vencida',
};

export const CLASE_ESTADO: Record<ReservaEstado, string> = {
  PENDIENTE: 'estado--pendiente',
  CONFIRMADA: 'estado--confirmada',
  FINALIZADA: 'estado--finalizada',
  CANCELADA: 'estado--cerrada',
  RECHAZADA: 'estado--cerrada',
  VENCIDA: 'estado--cerrada',
};

export const HORAS_PARA_CANCELAR = 48;

//* Plazos de pago (los mismos del backend: ReservaServicio)

/** Minutos para pagar online con Mercado Pago (ADR 0001). */
export const MINUTOS_PAGO_ONLINE = 15;
/** Pagar en el balneario solo se puede si la reserva empieza dentro de estos días (ADR 0007). */
export const DIAS_ANTICIPACION_PAGO_EN_BALNEARIO = 2;

//* Textos

export const TEXTO_PAGO =
  'Se paga al llegar al balneario, en efectivo, con tarjeta o con Mercado Pago. Si no te presentás a pagar el día de inicio, la reserva vence al terminar ese día y los recursos se liberan.';

//* Métodos de pago

export type MetodoPago = 'EFECTIVO' | 'TARJETA' | 'TRANSFERENCIA' | 'MERCADO_PAGO';

export const ETIQUETA_METODO_PAGO: Record<MetodoPago, string> = {
  EFECTIVO: 'Efectivo',
  TARJETA: 'Tarjeta',
  TRANSFERENCIA: 'Transferencia',
  MERCADO_PAGO: 'Mercado Pago',
};

/** Medios con los que se cobra en el balneario (tarjeta y Mercado Pago, con el posnet). */
export type MetodoCobro = Extract<MetodoPago, 'EFECTIVO' | 'TARJETA' | 'MERCADO_PAGO'>;

export const METODOS_COBRO: { valor: MetodoCobro; etiqueta: string }[] = [
  { valor: 'EFECTIVO', etiqueta: 'Efectivo' },
  { valor: 'TARJETA', etiqueta: 'Tarjeta (posnet)' },
  { valor: 'MERCADO_PAGO', etiqueta: 'Mercado Pago (posnet)' },
];

//* Acciones de reserva

export type AccionReserva =
  | 'CREADA'
  | 'CONFIRMADA'
  | 'RECHAZADA'
  | 'CANCELADA'
  | 'VENCIDA'
  | 'COBRO_REGISTRADO'
  | 'COBRO_ANULADO'
  | 'FINALIZADA'
  | 'REQUIERE_REVISION'
  | 'REVISION_RESUELTA';

export const ETIQUETA_ACCION: Record<AccionReserva, string> = {
  CREADA: 'Solicitud creada',
  CONFIRMADA: 'Confirmada',
  RECHAZADA: 'Rechazada',
  CANCELADA: 'Cancelada',
  VENCIDA: 'Venció sin pagarse',
  COBRO_REGISTRADO: 'Cobro registrado',
  COBRO_ANULADO: 'Cobro anulado',
  FINALIZADA: 'Finalizada',
  REQUIERE_REVISION: 'Requiere revisión',
  REVISION_RESUELTA: 'Revisión resuelta',
};

//* Interfaces de solicitudes 

export interface ReservaRequest {
  clientePublicId: string;
  modalidad: Modalidad;
  fechaInicio: string; //* 'YYYY-MM-DD'*
  fechaFin: string;
  recursosPublicIds: string[];
}

export interface CancelarReservaRequest {
  publicId: string;
  clientePublicId: string;
  fechaInicio: string;
  fechaFin: string;
  cancelarCocherasAsociadas: boolean;
}

export interface CancelarReserva {
  publicId?: string;
  clientePublicId: string;
  fechaInicio: string;
  fechaFin: string;
  cancelarCocherasAsociadas?: boolean;
}

export interface ReservaPresencialRequest extends ReservaRequest {
  cobrarAhora: boolean;
  /** Solo con cobrarAhora. Sin valor, el backend cobra en efectivo. */
  metodoPago?: MetodoCobro;
}


export interface ReservaFiltros {
  estado?: ReservaEstado;
  fechaDesde?: string;
  fechaHasta?: string;
  clientePublicId?: string;
}


export interface Reserva {
  publicId: string;
  clientePublicId: string;
  modalidad: Modalidad;
  montoTotal: number | null;
  fechaInicio: string;
  fechaFin: string;
  recursosPublicIds: string[];
  estadoReserva: ReservaEstado;
  recursosDetalle: RecursoResumen[];
  clienteNombre: string;
  clienteDni: number;
  fechaCreacion?: string | null;
  cobro?: CobroResumen | null;
  /** true: se eligió pagar online (Mercado Pago); false: se paga en el balneario. */
  pagoOnline?: boolean | null;
  /** Hay un aviso para revisar sin resolver (pago tardío, cochera cobrada sin alojamiento). */
  requiereRevision?: boolean | null;
  /** Última solicitud de cancelación del cliente (reserva pagada, ADR 0017). */
  solicitudCancelacion?: SolicitudCancelacion | null;
}

export interface SolicitudCancelacion {
  estado: 'PENDIENTE' | 'APROBADA' | 'RECHAZADA';
  fechaSolicitud: string;
  motivoRechazo: string | null;
}

export interface SolicitudCancelacionRequest {
  comentario: string | null;
  cancelarCocherasAsociadas: boolean;
}

// PedidoCancelacionDTO.comentario: @Size(max = 300)
export const MAX_COMENTARIO_CANCELACION = 300;


export interface RecursoResumen {
  publicId: string;
  nombre: string;
  tipo: TipoRecurso | null;
}

export interface CheckoutResponse {
  reservaPublicId: string;
  pagoPublicId: string;
  urlMercadoPago: string;
  montoTotal: number;
  mensaje: string;
}

export interface ReservaPresencialResponse {
  reserva: Reserva;
  comprobante: Comprobante | null;
}

export interface CobroResumen {
  monto: number;
  descuento: number;
  metodoPago: MetodoPago;
  fecha: string | null;
  cobradoPor: string | null;
}

export interface Comprobante {
  ticketPublicId: string;
  reservaPublicId: string;
  fecha: string;
  clienteNombre: string;
  clienteDni: number;
  recursos: RecursoResumen[];
  fechaInicio: string;
  fechaFin: string;
  modalidad: Modalidad;
  subtotal: number;
  descuentoPorcentaje: number;
  descuentoMonto: number;
  total: number;
  metodoPago: MetodoPago;
  cobradoPor: string | null;
  empleado: string | null;
}

//* Interfaces de historial

export interface EventoReserva {
  publicId: string;
  accion: AccionReserva;
  usuario: string;
  empleado: string | null;
  fecha: string;
  motivo: string | null;
  detalle: string | null;
}


export interface ClienteBusqueda {
  publicId: string;
  nombre: string;
  apellido: string;
  dni: number;
  activo: boolean;
}



export interface ReservaFormModel {
  clientePublicId: string;
  modalidad: Modalidad;
  fechaInicio: string;
  fechaFin: string;
  recursosPublicIds: string[];
}

export const reservaFormInicial = (): ReservaFormModel => ({
  clientePublicId: '',
  modalidad: 'DIA',
  fechaInicio: '',
  fechaFin: '',
  recursosPublicIds: [],
});

export const reservaSchema = schema<ReservaFormModel>((path) => {
  required(path.clientePublicId, { message: 'El cliente es obligatorio' });
  required(path.fechaInicio, { message: 'La fecha de inicio es obligatoria' });
  required(path.fechaFin, { message: 'La fecha de fin es obligatoria' });

  validate(path.recursosPublicIds, ({ value }) =>
    value().length === 0
      ? { kind: 'required', message: 'Seleccioná al menos un recurso' }
      : undefined,
  );

  validate(path.fechaFin, ({ value, valueOf }) => {
    const fin = value();
    const inicio = valueOf(path.fechaInicio);

    return fin && inicio && fin < inicio
      ? { kind: 'rangoFechas', message: 'La fecha de fin no puede ser anterior al inicio' }
      : undefined;
  });
});

export function formToReserva(value: ReservaFormModel): ReservaRequest {
  return { ...value };
}