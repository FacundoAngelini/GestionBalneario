// Estados de pago del pedido (EEstadoPedido del backend). El de cocina va aparte.
export type EstadoPedido = 'PENDIENTE_PAGO' | 'CONFIRMADO' | 'PREPARANDO' | 'ENTREGADO' | 'CANCELADO';

// Lo mínimo que usa el retorno de pago; el frontend de pedidos (hoja de ruta, punto 3) lo amplía
export interface Pedido {
  publicId: string;
  fechaPedido: string;
  estadoPedido: EstadoPedido;
  ubicacion: string | null;
  total: number;
}
