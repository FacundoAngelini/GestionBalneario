import { Producto } from '../../productos/data-access/producto-model';
import { MetodoPago } from '../../reservas/data-access/reserva-model';

// Copias exactas de los DTO y enums del backend (Pedidos/DTOs, Pedidos/Entity/Enum, Pagos/DTOs).
// Si cambia un DTO del backend, se cambia acá y en pedidos/README.md.

/** Estado de pago del pedido (EEstadoPedido). El de cocina va aparte (EstadoCocina). */
export type EstadoPedido = 'PENDIENTE_PAGO' | 'CONFIRMADO' | 'PREPARANDO' | 'ENTREGADO' | 'CANCELADO';

/** Avance en cocina y entrega (EEstadoCocina): PENDIENTE → PREPARANDO → LISTO → ENTREGADO. */
export type EstadoCocina = 'PENDIENTE' | 'PREPARANDO' | 'LISTO' | 'ENTREGADO';

/** Lugar del pedido (ETipoPedido). Mozo: solo MESA. Repartidor: solo CARPA y SOMBRILLA. */
export type TipoPedido = 'CARPA' | 'SOMBRILLA' | 'MESA';

/** Pedido online del cliente y pedido para llevar del cajero: solo carpa o sombrilla. */
export type TipoLugar = Extract<TipoPedido, 'CARPA' | 'SOMBRILLA'>;

/** Medios con que se cobra un pedido en el balneario: efectivo (con descuento) o posnet de Mercado Pago. */
export type MetodoCobroPedido = Extract<MetodoPago, 'EFECTIVO' | 'MERCADO_PAGO'>;

/** Estado de un pago (EestadoPago). */
export type EstadoPagoPedido = 'PAGADO' | 'PENDIENTE' | 'EN_PROCESO' | 'RECHAZADO' | 'ANULADO';

/** Una línea del pedido (DetallePedidoResponse). `precio` es el unitario al momento del pedido. */
export interface DetallePedido {
  publicId: string;
  cantidad: number;
  precio: number;
  producto: Producto;
  /** Avance de este producto: en una mesa puede haber uno entregado y otro todavía en cocina. */
  estadoCocina: EstadoCocina;
  /** Cuándo se cargó este producto (AAAA-MM-DDTHH:mm:ss). */
  fechaCreacion: string;
}

/** Cómo se cobró un pedido pagado (CobroPedidoDTO). */
export interface CobroPedido {
  /** Lo que se cobró, con el descuento aplicado. */
  monto: number;
  descuentoPorcentaje: number;
  metodoPago: MetodoPago;
  /** true: lo pagó el cliente online; false: efectivo o posnet. */
  online: boolean;
}

/** Pedido (PedidoResponse). */
export interface Pedido {
  publicId: string;
  /** Solo la fecha (AAAA-MM-DD). La hora está en fechaCreacion. */
  fechaPedido: string;
  /** Fecha y hora de creación (AAAA-MM-DDTHH:mm:ss). Desde F.6-B. */
  fechaCreacion: string;
  /** Solo pedido online sin pagar: hasta cuándo se puede pagar (creación + 10 minutos). null en el resto. */
  vencimientoPago: string | null;
  tipoPedido: TipoPedido;
  estadoPedido: EstadoPedido;
  detalles: DetallePedido[];
  empleadosIds: string[];
  /** El del producto más atrasado; el de cada producto está en detalles. */
  estadoCocina: EstadoCocina | null;
  /** "Carpa 12 — Pasillo 3" o "Mesa 12". */
  ubicacion: string | null;
  total: number;
  /** null en pedidos de mesa o de mostrador. */
  clienteNombre: string | null;
  /** Link de Mercado Pago del pedido online: al crearlo y en misPedidos() mientras no venció; null en el resto. */
  linkPago: string | null;
  /** Solo mesas: la cuenta no acepta ni quita productos. */
  cuentaCerrada: boolean;
  /** Solo mesas: AAAA-MM-DDTHH:mm:ss. */
  fechaCierreCuenta: string | null;
  /** Solo pedidos para llevar: lo cobra el repartidor al entregar. */
  pagaAlEntregar: boolean;
  /** Solo en GET /pedidos y con el pedido pagado; null o ausente en el resto. */
  cobro?: CobroPedido | null;
}

/** Una línea para crear o agregar (DetallePedidoRequest): cantidad 1 o más. */
export interface DetallePedidoRequest {
  cantidad: number;
  productoId: string;
}

/** POST /pedidos/mesa (PedidoLugarDTO): la mesa va en recursoPublicId. */
export interface PedidoMesaRequest {
  tipoPedido: 'MESA';
  recursoPublicId: string;
  pedidos: DetallePedidoRequest[];
}

/** POST /pedidos/lugar/online (PedidoLugarDTO): el cliente es obligatorio. */
export interface PedidoOnlineRequest {
  tipoPedido: TipoLugar;
  recursoPublicId: string;
  clienteId: string;
  pedidos: DetallePedidoRequest[];
}

/**
 * POST /pedidos/lugar/presencial (PedidoLugarDTO): paga ahora (EFECTIVO o MERCADO_PAGO con el posnet)
 * o paga el repartidor al entregar (pagaAlEntregar: true y sin metodoPago).
 */
export type PedidoPresencialRequest =
  | {
      tipoPedido: TipoLugar;
      recursoPublicId: string;
      pedidos: DetallePedidoRequest[];
      metodoPago: MetodoCobroPedido;
      pagaAlEntregar?: false;
    }
  | {
      tipoPedido: TipoLugar;
      recursoPublicId: string;
      pedidos: DetallePedidoRequest[];
      pagaAlEntregar: true;
    };

/** Una línea del ticket (TicketPedidoDTO.Linea). */
export interface LineaTicket {
  producto: string;
  cantidad: number;
  precioUnitario: number;
  subtotal: number;
}

/** Ticket de un pedido pagado (TicketPedidoDTO). */
export interface TicketPedido {
  ticketPublicId: string;
  /** AAAA-MM-DDTHH:mm:ss */
  fechaTicket: string;
  pedidoPublicId: string;
  ubicacion: string | null;
  lineas: LineaTicket[];
  subtotal: number;
  descuentoPorcentaje: number;
  descuentoMonto: number;
  total: number;
  metodoPago: MetodoPago;
  /** Nombre y apellido de quien cobró. */
  empleado: string | null;
}

/** Respuesta del pedido para llevar (PedidoPresencialResponse): ticket null si paga al entregar. */
export interface PedidoPresencialResponse {
  pedido: Pedido;
  ticket: TicketPedido | null;
}

/** POST /pedidos/{id}/cobrar-mesa (CobroMesaRequest). */
export interface CobroMesaRequest {
  metodoPago: MetodoCobroPedido;
}

/** PATCH /pedidos/{id}/cancelar-pagado (CancelarPedidoPagadoDTO). */
export interface CancelarPagadoRequest {
  motivo: string;
}
export const MIN_MOTIVO_CANCELACION = 5;
export const MAX_MOTIVO_CANCELACION = 300;

/** Mesa (MesaDTO, con los campos de RecursoDTO). */
export interface Mesa {
  publicId: string;
  nombre: string;
  esReservable: boolean;
  sectorPublicId: string;
  numero: number;
  capacidad: number;
}

/** Estado de cuenta de una mesa, calculado y filtrado por el backend. */
export interface EstadoMesa {
  mesaPublicId: string;
  numero: number;
  cuentaPublicId: string | null;
  cuentaCerrada: boolean;
}

/** Cotización autoritativa del cobro en efectivo; ningún importe se envía al cobrar. */
export interface CotizacionEfectivo {
  subtotal: number;
  descuentoPorcentaje: number;
  descuentoMonto: number;
  total: number;
}

/** Lo que cobró un empleado en el día (CierreDiaDTO.Empleado). */
export interface CierreEmpleado {
  /** null: cobró un usuario que no es empleado (el admin). */
  empleadoPublicId: string | null;
  nombre: string;
  /** EtipoRol; null sin empleado. */
  rol: string | null;
  /** Lo que tiene que entregar. */
  efectivo: number;
  posnet: number;
  /** Cobrado y anulado después: no suma a los otros importes. */
  anulado: number;
  cobros: number;
}

/** Cobros de pedidos de un día (CierreDiaDTO). No incluye reservas. */
export interface CierreDia {
  fecha: string;
  total: number;
  efectivo: number;
  posnet: number;
  online: number;
  cobros: number;
  anulado: number;
  cobrosAnulados: number;
  empleados: CierreEmpleado[];
}

/** Ticket de pago dentro de PagoDTO (TicketDTO). */
export interface TicketPago {
  publicId: string;
  fechaTicket: string;
  total: number;
  pagoPublicId: string;
  empleadoPublicId: string | null;
  pedidoPublicId: string | null;
}

/** Pago de un pedido (PagoDTO de GET /pagos/pedido/{id}). `eestadoPago` se llama así en el backend. */
export interface PagoPedido {
  publicId: string;
  monto: number;
  eestadoPago: EstadoPagoPedido;
  fechaPago: string;
  metodoPago: MetodoPago;
  descuento: number | null;
  ticketDTO: TicketPago | null;
}

/** Filtros de GET /pedidos. Fecha AAAA-MM-DD. */
export interface FiltrosPedidos {
  tipoPedido?: TipoPedido;
  estadoPedido?: EstadoPedido;
  fecha?: string;
}

// ---- Etiquetas y clases (reusan .estado--* de styles.css) ----

export const ETIQUETA_ESTADO_PEDIDO: Record<EstadoPedido, string> = {
  PENDIENTE_PAGO: 'Sin pagar',
  CONFIRMADO: 'Pagado',
  PREPARANDO: 'Preparando',
  ENTREGADO: 'Entregado',
  CANCELADO: 'Cancelado',
};

export const CLASE_ESTADO_PEDIDO: Record<EstadoPedido, string> = {
  PENDIENTE_PAGO: 'estado--pendiente',
  CONFIRMADO: 'estado--confirmada',
  PREPARANDO: 'estado--finalizada',
  ENTREGADO: 'estado--confirmada',
  CANCELADO: 'estado--cerrada',
};

export const ETIQUETA_ESTADO_COCINA: Record<EstadoCocina, string> = {
  PENDIENTE: 'En espera',
  PREPARANDO: 'Preparando',
  LISTO: 'Listo',
  ENTREGADO: 'Entregado',
};

export const CLASE_ESTADO_COCINA: Record<EstadoCocina, string> = {
  PENDIENTE: 'estado--pendiente',
  PREPARANDO: 'estado--finalizada',
  LISTO: 'estado--confirmada',
  ENTREGADO: 'estado--confirmada',
};

export const ETIQUETA_TIPO_PEDIDO: Record<TipoPedido, string> = {
  CARPA: 'Carpa',
  SOMBRILLA: 'Sombrilla',
  MESA: 'Mesa',
};

export const ETIQUETA_METODO_COBRO_PEDIDO: Record<MetodoCobroPedido, string> = {
  EFECTIVO: 'Efectivo',
  MERCADO_PAGO: 'Mercado Pago (posnet)',
};

/** Separa "Carpa 12 — Pasillo 3" en lugar ("Carpa 12") y pasillo ("Pasillo 3" o null). */
export const partirUbicacion = (ubicacion: string | null): { lugar: string; pasillo: string | null } => {
  const [lugar, pasillo] = (ubicacion ?? '').split(' — ');
  return { lugar: lugar ?? '', pasillo: pasillo ?? null };
};

/** Hora de un AAAA-MM-DDTHH:mm:ss, en 24 h: "14:08". */
export const horaDe = (iso: string): string =>
  new Date(iso).toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });

const palabras = (texto: string): string[] =>
  texto.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').match(/[a-z0-9]+/g) ?? [];

/** Busca un lugar por el comienzo de cada palabra ("12", "carpa 1"); "pasillo 3" busca ese pasillo exacto. */
export const coincideLugar = (texto: string | null, busqueda: string): boolean => {
  const delTexto = palabras(texto ?? '');
  const buscadas = palabras(busqueda);
  const i = buscadas.indexOf('pasillo');
  const pasillo = i >= 0 ? buscadas[i + 1] : undefined;
  if (pasillo) {
    if (delTexto[delTexto.indexOf('pasillo') + 1] !== pasillo || !delTexto.includes('pasillo')) return false;
    buscadas.splice(i, 2);
  }
  return buscadas.every((buscada) => delTexto.some((palabra) => palabra.startsWith(buscada)));
};

/** Productos del pedido que están en ese estado de cocina. */
export const detallesEn = (pedido: Pedido, estado: EstadoCocina): DetallePedido[] =>
  pedido.detalles.filter((d) => d.estadoCocina === estado);

/** Minutos transcurridos desde la creación (nunca negativo). */
export const minutosDesde = (fechaCreacion: string, ahora: Date = new Date()): number =>
  Math.max(0, Math.floor((ahora.getTime() - new Date(fechaCreacion).getTime()) / 60000));

/** Los primeros 8 caracteres del publicId, como en reservas y pagos. */
export const codigoPedido = (publicId: string): string => publicId.slice(0, 8);
