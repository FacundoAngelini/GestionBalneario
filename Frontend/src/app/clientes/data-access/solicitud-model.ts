/**
 * Solicitudes de los clientes (G.2): copia de SolicitudClienteDTO, ETipoSolicitud y EEstadoSolicitud del backend.
 * Hoy solo existe la reactivación de la cuenta. Para sumar el cambio de DNI: agregar 'CAMBIO_DNI' a TipoSolicitud
 * (TypeScript exige su etiqueta), sus datos opcionales a la interfaz y su bloque en ui/detalle-solicitud.
 */
export type TipoSolicitud = 'REACTIVACION';
export type EstadoSolicitud = 'PENDIENTE' | 'APROBADA' | 'RECHAZADA';

export const ETIQUETA_TIPO_SOLICITUD: Record<TipoSolicitud, string> = {
  REACTIVACION: 'Reactivación de cuenta',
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
}

// RechazoSolicitudDTO.motivo: @Size(min = 5, max = 300)
export const MIN_MOTIVO_RECHAZO = 5;
export const MAX_MOTIVO_RECHAZO = 300;
