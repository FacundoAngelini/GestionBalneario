import {
  CLASE_ESTADO_COCINA,
  CLASE_ESTADO_PEDIDO,
  codigoPedido,
  EstadoCocina,
  EstadoPedido,
  ETIQUETA_ESTADO_COCINA,
  ETIQUETA_ESTADO_PEDIDO,
  ETIQUETA_TIPO_PEDIDO,
  minutosDesde,
  partirUbicacion,
  TipoPedido,
} from './pedido-model';

// Los valores de los enums del backend (EEstadoPedido, EEstadoCocina, ETipoPedido)
const ESTADOS_PEDIDO: EstadoPedido[] = ['PENDIENTE_PAGO', 'CONFIRMADO', 'PREPARANDO', 'ENTREGADO', 'CANCELADO'];
const ESTADOS_COCINA: EstadoCocina[] = ['PENDIENTE', 'PREPARANDO', 'LISTO', 'ENTREGADO'];
const TIPOS: TipoPedido[] = ['CARPA', 'SOMBRILLA', 'MESA'];

describe('pedido-model', () => {
  it('cada estado de pago tiene etiqueta y clase', () => {
    expect(Object.keys(ETIQUETA_ESTADO_PEDIDO).sort()).toEqual([...ESTADOS_PEDIDO].sort());
    for (const e of ESTADOS_PEDIDO) expect(CLASE_ESTADO_PEDIDO[e]).toMatch(/^estado--/);
  });

  it('cada estado de cocina tiene etiqueta y clase', () => {
    expect(Object.keys(ETIQUETA_ESTADO_COCINA).sort()).toEqual([...ESTADOS_COCINA].sort());
    for (const e of ESTADOS_COCINA) expect(CLASE_ESTADO_COCINA[e]).toMatch(/^estado--/);
  });

  it('cada tipo de pedido tiene etiqueta', () => {
    expect(Object.keys(ETIQUETA_TIPO_PEDIDO).sort()).toEqual([...TIPOS].sort());
  });

  it('el código son los primeros 8 caracteres', () => {
    expect(codigoPedido('a1b2c3d4-e5f6')).toBe('a1b2c3d4');
  });

  it('separa carpa y pasillo', () => {
    expect(partirUbicacion('Carpa 12 — Pasillo 3')).toEqual({ lugar: 'Carpa 12', pasillo: 'Pasillo 3' });
    expect(partirUbicacion('Sombrilla 4')).toEqual({ lugar: 'Sombrilla 4', pasillo: null });
    expect(partirUbicacion(null)).toEqual({ lugar: '', pasillo: null });
  });

  it('calcula los minutos de antigüedad sin dar negativos', () => {
    const ahora = new Date('2026-01-01T12:10:00');
    expect(minutosDesde('2026-01-01T12:00:00', ahora)).toBe(10);
    expect(minutosDesde('2026-01-01T12:30:00', ahora)).toBe(0);
  });
});
