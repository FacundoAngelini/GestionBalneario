import { Reserva } from '../../../reservas/data-access/reserva-model';
import { EstadoPedido, Pedido, TipoLugar } from '../../data-access/pedido-model';

// Reglas de la pantalla del cliente (F.6), sin Angular: se prueban solas en pedido-cliente.spec.ts.

/** Carpa o sombrilla a la que el cliente puede pedir. */
export interface LugarPedido {
  publicId: string;
  nombre: string;
  tipo: TipoLugar;
}

const TIPOS_LUGAR: readonly string[] = ['CARPA', 'SOMBRILLA'];

/**
 * Lugares a los que se puede pedir hoy: las carpas y sombrillas de las reservas CONFIRMADAS que incluyen
 * la fecha `hoy` (AAAA-MM-DD). Es la misma regla que valida el backend (si no, 422). Sin repetidos y por nombre.
 */
export function lugaresParaPedir(reservas: readonly Reserva[], hoy: string): LugarPedido[] {
  const lugares = new Map<string, LugarPedido>();
  for (const r of reservas) {
    if (r.estadoReserva !== 'CONFIRMADA' || r.fechaInicio > hoy || r.fechaFin < hoy) continue;
    for (const recurso of r.recursosDetalle ?? []) {
      if (!recurso.tipo || !TIPOS_LUGAR.includes(recurso.tipo)) continue;
      lugares.set(recurso.publicId, {
        publicId: recurso.publicId,
        nombre: recurso.nombre,
        tipo: recurso.tipo as TipoLugar,
      });
    }
  }
  return [...lugares.values()].sort((a, b) => a.nombre.localeCompare(b.nombre, 'es', { numeric: true }));
}

/** AAAA-MM-DDTHH:mm:ss (con o sin fracción) a milisegundos, en hora local como el backend. */
function instante(iso: string): number {
  return new Date(iso.slice(0, 19)).getTime();
}

/** Milisegundos que quedan para pagar; null si el pedido no vence (pagado, cancelado, mesa, para llevar). */
export function msParaPagar(pedido: Pedido, ahora: number): number | null {
  if (pedido.estadoPedido !== 'PENDIENTE_PAGO' || !pedido.vencimientoPago) return null;
  return Math.max(0, instante(pedido.vencimientoPago) - ahora);
}

/** Online sin pagar, dentro del plazo y con link: se ofrece "Pagar con Mercado Pago". */
export function puedePagar(pedido: Pedido, ahora: number): boolean {
  const restante = msParaPagar(pedido, ahora);
  return restante !== null && restante > 0 && !!pedido.linkPago;
}

/** Online sin pagar y dentro del plazo: el cliente lo puede cancelar (un pagado lo cancela la caja). */
export function puedeCancelar(pedido: Pedido, ahora: number): boolean {
  const restante = msParaPagar(pedido, ahora);
  return restante !== null && restante > 0 && !pedido.pagaAlEntregar;
}

/** "7:05" a partir de milisegundos (redondea hacia arriba los segundos). */
export function formatoCuentaRegresiva(ms: number): string {
  const segundos = Math.ceil(Math.max(0, ms) / 1000);
  const minutos = Math.floor(segundos / 60);
  return `${minutos}:${String(segundos % 60).padStart(2, '0')}`;
}

/** Un pedido en curso: sin pagar dentro del plazo, o pagado y todavía sin entregar. */
export function esPedidoEnCurso(pedido: Pedido, ahora: number): boolean {
  if (pedido.estadoPedido === 'CANCELADO') return false;
  if (pedido.estadoPedido === 'PENDIENTE_PAGO') return (msParaPagar(pedido, ahora) ?? 0) > 0;
  return pedido.estadoCocina !== 'ENTREGADO';
}

/** El estado de cocina solo le importa al cliente cuando el pedido está pagado (antes no entra a cocina). */
export function mostrarEstadoCocina(estado: EstadoPedido): boolean {
  return estado !== 'PENDIENTE_PAGO' && estado !== 'CANCELADO';
}
