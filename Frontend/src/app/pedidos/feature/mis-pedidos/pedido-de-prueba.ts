import { Pedido } from '../../data-access/pedido-model';

// Datos de prueba para los tests de la pantalla del cliente (solo los importan los .spec.ts).

export const HOY = '2026-12-09';

/** Pedido online de carpa sin pagar, creado hoy a las 12:00 y con plazo hasta las 12:10. */
export const pedidoDePrueba = (cambios: Partial<Pedido> = {}): Pedido => ({
  publicId: 'a1b2c3d4-e5f6-4a8b-9c0d-1e2f3a4b5c6d',
  fechaPedido: HOY,
  fechaCreacion: `${HOY}T12:00:00`,
  vencimientoPago: `${HOY}T12:10:00`,
  tipoPedido: 'CARPA',
  estadoPedido: 'PENDIENTE_PAGO',
  detalles: [],
  empleadosIds: [],
  estadoCocina: 'PENDIENTE',
  ubicacion: 'Carpa 12 — Pasillo 3',
  total: 5000,
  clienteNombre: 'Ana',
  linkPago: 'https://mp.test/pagar',
  cuentaCerrada: false,
  fechaCierreCuenta: null,
  pagaAlEntregar: false,
  ...cambios,
});
