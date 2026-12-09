import { AccionReserva, ETIQUETA_ACCION } from './reserva-model';

/**
 * Copia a mano de EAccionReserva del backend
 * (Backend/.../Reservas/Entity/EAccionReserva.java). Al agregar una acción allá, agregarla acá:
 * TypeScript no puede leer el enum de Java, y sin etiqueta el evento se ve sin texto en el historial.
 */
const ACCIONES_DEL_BACKEND: AccionReserva[] = [
  'CREADA',
  'CONFIRMADA',
  'RECHAZADA',
  'CANCELADA',
  'VENCIDA',
  'COBRO_REGISTRADO',
  'COBRO_ANULADO',
  'FINALIZADA',
  'REQUIERE_REVISION',
  'REVISION_RESUELTA',
];

describe('ETIQUETA_ACCION', () => {
  it.each(ACCIONES_DEL_BACKEND)('tiene etiqueta para %s', (accion) => {
    expect(ETIQUETA_ACCION[accion]?.trim()).toBeTruthy();
  });

  it('muestra "Finalizada" para el evento del scheduler de finalización', () => {
    expect(ETIQUETA_ACCION.FINALIZADA).toBe('Finalizada');
  });

  it('no tiene etiquetas de acciones que el backend no conoce', () => {
    expect(Object.keys(ETIQUETA_ACCION).sort()).toEqual([...ACCIONES_DEL_BACKEND].sort());
  });
});
