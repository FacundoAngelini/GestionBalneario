import { ETIQUETA_ACCION_CLIENTE } from './cliente-model';
import {
  ETIQUETA_ESTADO_SOLICITUD,
  ETIQUETA_LADO_DNI,
  ETIQUETA_TIPO_SOLICITUD,
  TIPOS_SOLICITUD,
  TipoSolicitud,
} from './solicitud-model';

// Copias a mano de los enums del backend (ETipoSolicitud, EEstadoSolicitud y EAccionCliente)
const TIPOS_BACKEND = ['REACTIVACION', 'CAMBIO_DNI', 'CANCELACION_RESERVA'];
const LADOS_BACKEND = ['FRENTE', 'DORSO'];
const ESTADOS_BACKEND = ['PENDIENTE', 'APROBADA', 'RECHAZADA'];
const ACCIONES_CLIENTE_BACKEND = [
  'ALTA', 'DATOS_MODIFICADOS', 'BAJA', 'REACTIVADO', 'SOLICITUD_REACTIVACION', 'SOLICITUD_RECHAZADA',
  'SOLICITUD_CAMBIO_DNI', 'DNI_CAMBIADO',
];

describe('solicitud-model', () => {
  it('todo tipo del backend tiene etiqueta y aparece en el filtro', () => {
    expect(TIPOS_SOLICITUD).toEqual(TIPOS_BACKEND);
    for (const tipo of TIPOS_BACKEND) expect(ETIQUETA_TIPO_SOLICITUD[tipo as TipoSolicitud]).toBeTruthy();
  });

  it('los lados del DNI son los del backend (ELadoDni)', () => {
    expect(Object.keys(ETIQUETA_LADO_DNI)).toEqual(LADOS_BACKEND);
  });

  it('todo estado del backend tiene etiqueta', () => {
    expect(Object.keys(ETIQUETA_ESTADO_SOLICITUD).sort()).toEqual([...ESTADOS_BACKEND].sort());
  });

  it('las acciones nuevas del historial del cliente tienen etiqueta', () => {
    expect(Object.keys(ETIQUETA_ACCION_CLIENTE).sort()).toEqual([...ACCIONES_CLIENTE_BACKEND].sort());
  });
});
