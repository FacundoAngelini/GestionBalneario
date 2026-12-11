import { aIso, desdeIso } from '../../core/utils/fechas';
import { Modalidad, RecursoCatalogo } from '../../recursos/data-access/recurso-model';
import { DIAS_ANTICIPACION_PAGO_EN_BALNEARIO, HORAS_PARA_CANCELAR } from './reserva-model';

const MS_POR_DIA = 86_400_000;

const sumarDias = (fecha: Date, dias: number): Date =>
  new Date(fecha.getFullYear(), fecha.getMonth(), fecha.getDate() + dias);

const sumarMeses = (fecha: Date, meses: number): Date => {
  const destino = new Date(fecha.getFullYear(), fecha.getMonth() + meses, 1);
  const ultimoDia = new Date(destino.getFullYear(), destino.getMonth() + 1, 0).getDate();
  destino.setDate(Math.min(fecha.getDate(), ultimoDia));
  return destino;
};

export const diasEntre = (inicio: string, fin: string): number => {
  const a = desdeIso(inicio);
  const b = desdeIso(fin);
  return a && b ? Math.round((b.getTime() - a.getTime()) / MS_POR_DIA) + 1 : 0;
};

//hasta que dia dura la reserva segun la modalidad
export function fechaFinEfectiva(
  modalidad: Modalidad,
  inicio: string,
  finBuscado: string,
  finTemporada: string | null,
): string | null {
  const desde = desdeIso(inicio);
  if (!desde) return null;
  switch (modalidad) {
    case 'DIA':
      return finBuscado;
    case 'QUINCENA':
      return aIso(sumarDias(desde, 14));
    case 'MES':
      return aIso(sumarDias(sumarMeses(desde, 1), -1));
    case 'TEMPORADA':
      return finTemporada;
  }
}

//precio que el backend toma
export const precioVigente = (
  recurso: RecursoCatalogo,
  modalidad: Modalidad,
  inicio: string,
): number | null =>
  recurso.precios?.find(
    (p) => p.modalidad === modalidad && p.fechaVigencia <= inicio && inicio <= p.fechaCaducada,
  )?.precio ?? null;

  /** Total de un recurso en el periodo. */
export function totalRecurso(
  recurso: RecursoCatalogo,
  modalidad: Modalidad,
  inicio: string,
  dias: number,
): number | null {
  const precio = precioVigente(recurso, modalidad, inicio);
  if (precio === null) return null;
  return modalidad === 'DIA' ? precio * dias : precio;
}

/** Los plazos se cuentan en hora argentina, como el backend, sin importar la zona del dispositivo (sin horario de verano). */
const HORAS_UTC_ARGENTINA = 3;

/**
 * El cliente cancela hasta HORAS_PARA_CANCELAR horas antes de las 00:00 del primer día; justo en el límite
 * todavía puede (ReservaServicio.cancelarReservaConAnticipacion).
 */
export const plazoDeCancelacionVigente = (fechaInicio: string, ahora = Date.now()): boolean => {
  const inicio = Date.parse(`${fechaInicio}T00:00:00-0${HORAS_UTC_ARGENTINA}:00`);
  return ahora <= inicio - HORAS_PARA_CANCELAR * 3_600_000; // con una fecha inválida (NaN) da false
};

/** Último día de inicio con el que se puede pagar en el balneario: hoy en Argentina + 2 días. */
export const limitePagoEnBalneario = (ahora = Date.now()): string =>
  new Date(ahora - HORAS_UTC_ARGENTINA * 3_600_000 + DIAS_ANTICIPACION_PAGO_EN_BALNEARIO * MS_POR_DIA)
    .toISOString()
    .slice(0, 10);
