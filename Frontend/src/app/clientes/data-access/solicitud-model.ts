import { MetodoPago, ReservaEstado } from '../../reservas/data-access/reserva-model';

/**
 * Solicitudes de los clientes: copia de SolicitudClienteDTO, ETipoSolicitud y EEstadoSolicitud del backend.
 * Tipos: reactivación de la cuenta (G.2), cambio de DNI (G.3) y cancelación de una reserva pagada (ADR 0017). Un tipo nuevo va en TipoSolicitud
 * (TypeScript exige su etiqueta), sus datos opcionales en la interfaz y su bloque en ui/detalle-solicitud.
 */
export type TipoSolicitud = 'REACTIVACION' | 'CAMBIO_DNI' | 'CANCELACION_RESERVA';
export type EstadoSolicitud = 'PENDIENTE' | 'APROBADA' | 'RECHAZADA';

export const ETIQUETA_TIPO_SOLICITUD: Record<TipoSolicitud, string> = {
  REACTIVACION: 'Reactivación de cuenta',
  CAMBIO_DNI: 'Cambio de DNI',
  CANCELACION_RESERVA: 'Cancelación de reserva',
};

/** Cara del DNI (ELadoDni del backend). */
export type LadoDni = 'FRENTE' | 'DORSO';

export const ETIQUETA_LADO_DNI: Record<LadoDni, string> = {
  FRENTE: 'Frente',
  DORSO: 'Dorso',
};

export const ETIQUETA_ESTADO_SOLICITUD: Record<EstadoSolicitud, string> = {
  PENDIENTE: 'Pendiente',
  APROBADA: 'Aprobada',
  RECHAZADA: 'Rechazada',
};

export const TIPOS_SOLICITUD = Object.keys(ETIQUETA_TIPO_SOLICITUD) as TipoSolicitud[];

export interface SolicitudCliente {
  publicId: string;
  tipo: TipoSolicitud;
  estado: EstadoSolicitud;
  fechaSolicitud: string;
  comentario: string | null;
  clientePublicId: string;
  clienteNombre: string;
  clienteApellido: string;
  dni: number;
  email: string;
  nombreUsuario: string | null;
  clienteActivo: boolean;
  fechaResolucion: string | null;
  revisor: string | null;
  motivoRechazo: string | null;
  /** Cambio de DNI: el número que pide el cliente (null en otros tipos). */
  dniSolicitado: number | null;
  /** Cambio de DNI pendiente: las fotos se pueden pedir. Al resolverla se borran. */
  tieneFotos: boolean;
  /** Cancelación de una reserva: sus datos (null en otros tipos). */
  reserva: SolicitudReserva | null;
}

/** SolicitudReservaDTO. Pendiente: monto incluye lo pagado por las cocheras que se cancelarían con ella. */
export interface SolicitudReserva {
  publicId: string;
  estado: ReservaEstado;
  fechaInicio: string;
  fechaFin: string;
  recursos: string[];
  cocherasAsociadas: string[];
  monto: number;
  metodoPago: MetodoPago | null;
}

// RechazoSolicitudDTO.motivo: @Size(min = 5, max = 300)
export const MIN_MOTIVO_RECHAZO = 5;
export const MAX_MOTIVO_RECHAZO = 300;
