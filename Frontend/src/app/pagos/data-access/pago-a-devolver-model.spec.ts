import {
  dondeSeDevuelve,
  ETIQUETA_MOTIVO_CLIENTE,
  ETIQUETA_MOTIVO_DEVOLUCION,
  medioDevolucionCliente,
  MotivoDevolucion,
} from './pago-a-devolver-model';

/**
 * Copia a mano de EMotivoDevolucion del backend (Pagos/Entity/Enum/EMotivoDevolucion.java).
 * Al agregar un motivo allá, agregarlo acá: sin etiqueta, la tarjeta se ve sin título.
 */
const MOTIVOS_DEL_BACKEND: MotivoDevolucion[] = [
  'SEGUNDO_PAGO',
  'MONTO_NO_COINCIDE',
  'REFERENCIA_NO_COINCIDE',
  'PAGO_TARDIO',
  'CANCELACION_PEDIDO_PAGADO',
  'COBRO_RESERVA_ANULADO',
];

describe('ETIQUETA_MOTIVO_DEVOLUCION', () => {
  it.each(MOTIVOS_DEL_BACKEND)('tiene etiqueta para %s', (motivo) => {
    expect(ETIQUETA_MOTIVO_DEVOLUCION[motivo]?.trim()).toBeTruthy();
  });

  it('no tiene etiquetas de motivos que el backend no conoce', () => {
    expect(Object.keys(ETIQUETA_MOTIVO_DEVOLUCION).sort()).toEqual([...MOTIVOS_DEL_BACKEND].sort());
  });
});

describe('dondeSeDevuelve', () => {
  it('un pago online (con id de Mercado Pago) se devuelve desde el panel', () => {
    expect(dondeSeDevuelve({ paymentIdMp: '123', metodoPago: 'MERCADO_PAGO' })).toBe(
      'Desde el panel de Mercado Pago (pago 123)',
    );
  });

  it('Mercado Pago sin id es el posnet', () => {
    expect(dondeSeDevuelve({ paymentIdMp: null, metodoPago: 'MERCADO_PAGO' })).toBe('Por el mismo medio: Posnet');
  });

  it('efectivo y tarjeta se devuelven por el mismo medio', () => {
    expect(dondeSeDevuelve({ paymentIdMp: null, metodoPago: 'EFECTIVO' })).toBe('Por el mismo medio: Efectivo');
    expect(dondeSeDevuelve({ paymentIdMp: null, metodoPago: 'TARJETA' })).toBe('Por el mismo medio: Tarjeta');
  });

  it('sin medio conocido', () => {
    expect(dondeSeDevuelve({ paymentIdMp: null, metodoPago: null })).toBe('Por el mismo medio con que se cobró');
  });
});

describe('textos para el cliente (C.6c)', () => {
  it('cada motivo del backend tiene su etiqueta para el cliente', () => {
    for (const m of MOTIVOS_DEL_BACKEND) expect(ETIQUETA_MOTIVO_CLIENTE[m]).toBeTruthy();
  });

  it('online vuelve por Mercado Pago; el resto, en el balneario', () => {
    expect(medioDevolucionCliente({ online: true })).toBe('por Mercado Pago');
    expect(medioDevolucionCliente({ online: false })).toBe('en el balneario');
  });
});
