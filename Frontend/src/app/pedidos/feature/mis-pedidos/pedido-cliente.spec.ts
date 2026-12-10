import { Reserva } from '../../../reservas/data-access/reserva-model';
import {
  esPedidoEnCurso,
  formatoCuentaRegresiva,
  lugaresParaPedir,
  mostrarEstadoCocina,
  msParaPagar,
  puedeCancelar,
  puedePagar,
} from './pedido-cliente';
import { HOY, pedidoDePrueba } from './pedido-de-prueba';

const reserva = (cambios: Partial<Reserva>): Reserva => ({
  publicId: 'res',
  clientePublicId: 'cli',
  modalidad: 'DIA',
  montoTotal: 1000,
  fechaInicio: HOY,
  fechaFin: HOY,
  recursosPublicIds: [],
  estadoReserva: 'CONFIRMADA',
  recursosDetalle: [{ publicId: 'c12', nombre: 'Carpa 12', tipo: 'CARPA' }],
  clienteNombre: 'Ana',
  clienteDni: 1,
  ...cambios,
});

const a = (hora: string) => new Date(`${HOY}T${hora}`).getTime();

describe('lugaresParaPedir', () => {
  it('toma las carpas y sombrillas de reservas confirmadas que incluyen hoy', () => {
    const lugares = lugaresParaPedir(
      [
        reserva({
          fechaInicio: '2026-12-01',
          fechaFin: '2026-12-15',
          recursosDetalle: [
            { publicId: 's3', nombre: 'Sombrilla 3', tipo: 'SOMBRILLA' },
            { publicId: 'co1', nombre: 'Cochera 1', tipo: 'COCHERA' },
          ],
        }),
        reserva({}),
      ],
      HOY,
    );
    expect(lugares).toEqual([
      { publicId: 'c12', nombre: 'Carpa 12', tipo: 'CARPA' },
      { publicId: 's3', nombre: 'Sombrilla 3', tipo: 'SOMBRILLA' },
    ]);
  });

  it('descarta reservas que no están confirmadas o no incluyen hoy', () => {
    const lugares = lugaresParaPedir(
      [
        reserva({ estadoReserva: 'PENDIENTE' }),
        reserva({ estadoReserva: 'FINALIZADA' }),
        reserva({ fechaInicio: '2026-12-10', fechaFin: '2026-12-11' }),
        reserva({ fechaInicio: '2026-12-01', fechaFin: '2026-12-08' }),
      ],
      HOY,
    );
    expect(lugares).toEqual([]);
  });

  it('no repite un lugar que está en dos reservas y ordena por número', () => {
    const lugares = lugaresParaPedir(
      [
        reserva({ recursosDetalle: [{ publicId: 'c12', nombre: 'Carpa 12', tipo: 'CARPA' }] }),
        reserva({
          recursosDetalle: [
            { publicId: 'c12', nombre: 'Carpa 12', tipo: 'CARPA' },
            { publicId: 'c2', nombre: 'Carpa 2', tipo: 'CARPA' },
          ],
        }),
      ],
      HOY,
    );
    expect(lugares.map((l) => l.nombre)).toEqual(['Carpa 2', 'Carpa 12']);
  });

  it('ignora recursos sin tipo', () => {
    expect(lugaresParaPedir([reserva({ recursosDetalle: [{ publicId: 'x', nombre: 'X', tipo: null }] })], HOY)).toEqual([]);
  });
});

describe('plazo para pagar', () => {
  it('calcula lo que falta y no baja de cero', () => {
    const p = pedidoDePrueba();
    expect(msParaPagar(p, a('12:07:30'))).toBe(150_000);
    expect(msParaPagar(p, a('12:11:00'))).toBe(0);
  });

  it('acepta el vencimiento con fracción de segundo', () => {
    const p = pedidoDePrueba({ vencimientoPago: `${HOY}T12:10:00.123456` });
    expect(msParaPagar(p, a('12:09:00'))).toBe(60_000);
  });

  it('no hay plazo si está pagado, cancelado o no trae vencimiento', () => {
    expect(msParaPagar(pedidoDePrueba({ estadoPedido: 'CONFIRMADO' }), a('12:01:00'))).toBeNull();
    expect(msParaPagar(pedidoDePrueba({ estadoPedido: 'CANCELADO' }), a('12:01:00'))).toBeNull();
    expect(msParaPagar(pedidoDePrueba({ vencimientoPago: null }), a('12:01:00'))).toBeNull();
  });

  it('se puede pagar dentro del plazo y con link', () => {
    expect(puedePagar(pedidoDePrueba(), a('12:05:00'))).toBe(true);
    expect(puedePagar(pedidoDePrueba({ linkPago: null }), a('12:05:00'))).toBe(false);
    expect(puedePagar(pedidoDePrueba(), a('12:10:00'))).toBe(false);
  });

  it('se puede cancelar solo sin pagar y dentro del plazo', () => {
    expect(puedeCancelar(pedidoDePrueba({ linkPago: null }), a('12:05:00'))).toBe(true);
    expect(puedeCancelar(pedidoDePrueba(), a('12:10:01'))).toBe(false);
    expect(puedeCancelar(pedidoDePrueba({ estadoPedido: 'CONFIRMADO' }), a('12:05:00'))).toBe(false);
    expect(puedeCancelar(pedidoDePrueba({ pagaAlEntregar: true }), a('12:05:00'))).toBe(false);
  });

  it('formatea la cuenta regresiva en minutos y segundos', () => {
    expect(formatoCuentaRegresiva(425_000)).toBe('7:05');
    expect(formatoCuentaRegresiva(59_001)).toBe('1:00');
    expect(formatoCuentaRegresiva(0)).toBe('0:00');
    expect(formatoCuentaRegresiva(-5)).toBe('0:00');
  });
});

describe('pedido en curso', () => {
  it('sin pagar cuenta solo dentro del plazo', () => {
    expect(esPedidoEnCurso(pedidoDePrueba(), a('12:05:00'))).toBe(true);
    expect(esPedidoEnCurso(pedidoDePrueba(), a('12:15:00'))).toBe(false);
  });

  it('pagado cuenta hasta que se entrega; cancelado nunca', () => {
    expect(esPedidoEnCurso(pedidoDePrueba({ estadoPedido: 'CONFIRMADO', estadoCocina: 'LISTO' }), 0)).toBe(true);
    expect(esPedidoEnCurso(pedidoDePrueba({ estadoPedido: 'CONFIRMADO', estadoCocina: 'ENTREGADO' }), 0)).toBe(false);
    expect(esPedidoEnCurso(pedidoDePrueba({ estadoPedido: 'CANCELADO' }), 0)).toBe(false);
  });

  it('el estado de cocina se muestra solo con el pedido pagado', () => {
    expect(mostrarEstadoCocina('PENDIENTE_PAGO')).toBe(false);
    expect(mostrarEstadoCocina('CANCELADO')).toBe(false);
    expect(mostrarEstadoCocina('CONFIRMADO')).toBe(true);
  });
});
