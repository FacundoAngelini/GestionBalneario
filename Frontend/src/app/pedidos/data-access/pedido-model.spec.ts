import {
  CLASE_ESTADO_COCINA,
  CLASE_ESTADO_PEDIDO,
  codigoPedido,
  EstadoCocina,
  EstadoPedido,
  ETIQUETA_ESTADO_COCINA,
  ETIQUETA_ESTADO_PEDIDO,
  ETIQUETA_TIPO_PEDIDO,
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
});
