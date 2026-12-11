import { HttpErrorResponse } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { mensajeAmigable } from '../../core/utils/errores';
import { Dialogos } from '../../shared/mensaje-dialog/dialogos';

/** Qué se estaba haciendo cuando falló: elige el título y el texto de respaldo. */
export type AccionPedido =
  | 'cargar'
  | 'crear'
  | 'agregarProducto'
  | 'quitarProducto'
  | 'cambiarEstadoCocina'
  | 'entregar'
  | 'cancelar'
  | 'cancelarPagado'
  | 'cuentaMesa'
  | 'cerrarCuenta'
  | 'reabrirCuenta'
  | 'liberarMesa'
  | 'cobrar'
  | 'ticket';

export const TITULO_ERROR_PEDIDO: Record<AccionPedido, string> = {
  cargar: 'No se pudieron cargar los pedidos',
  crear: 'No se pudo cargar el pedido',
  agregarProducto: 'No se pudo agregar el producto',
  quitarProducto: 'No se pudo quitar el producto',
  cambiarEstadoCocina: 'No se pudo cambiar el estado',
  entregar: 'No se pudo marcar como entregado',
  cancelar: 'No se pudo cancelar el pedido',
  cancelarPagado: 'No se pudo cancelar el pedido pagado',
  cuentaMesa: 'No se pudo abrir la cuenta de la mesa',
  cerrarCuenta: 'No se pudo cerrar la cuenta',
  reabrirCuenta: 'No se pudo reabrir la cuenta',
  liberarMesa: 'No se pudo liberar la mesa',
  cobrar: 'No se pudo registrar el cobro',
  ticket: 'No se pudo obtener el ticket',
};

// Texto cuando el backend no manda un mensaje útil
const RESPALDO: Record<AccionPedido, string> = {
  cargar: 'Intentá de nuevo en unos segundos.',
  crear: 'Revisá los productos y el lugar, y volvé a intentar.',
  agregarProducto: 'La cuenta puede estar cerrada o ya cobrada.',
  quitarProducto: 'La cuenta puede estar cerrada o ya cobrada.',
  cambiarEstadoCocina: 'El pedido pudo haber cambiado. Actualizá la lista.',
  entregar: 'Si el pedido paga al entregar, primero hay que cobrarlo.',
  cancelar: 'El pedido pudo haberse pagado o cancelado.',
  cancelarPagado: 'El pedido pudo haberse cancelado antes.',
  cuentaMesa: 'La mesa puede tener ya una cuenta abierta.',
  cerrarCuenta: 'La cuenta tiene que tener al menos un producto.',
  reabrirCuenta: 'La cuenta pudo haberse cobrado.',
  liberarMesa: 'La cuenta pudo haber recibido productos.',
  cobrar: 'El pedido pudo haberse cobrado o cancelado.',
  ticket: 'Intentá de nuevo.',
};

const NO_ENCONTRADO: Record<AccionPedido, string> = {
  cargar: 'No se encontró lo que buscabas.',
  crear: 'El lugar o alguno de los productos ya no existe.',
  agregarProducto: 'El pedido o el producto ya no existe.',
  quitarProducto: 'Esa línea ya no está en la cuenta.',
  cambiarEstadoCocina: 'El pedido ya no existe.',
  entregar: 'El pedido ya no existe.',
  cancelar: 'El pedido ya no existe.',
  cancelarPagado: 'El pedido ya no existe.',
  cuentaMesa: 'La mesa no tiene una cuenta abierta.',
  cerrarCuenta: 'El pedido ya no existe.',
  reabrirCuenta: 'El pedido ya no existe.',
  liberarMesa: 'El pedido ya no existe.',
  cobrar: 'El pedido ya no existe.',
  ticket: 'El pedido todavía no tiene ticket.',
};

const SIN_PERMISO = 'No tenés permiso para hacer esto con este pedido.';
const YA_COBRADO = 'El pedido ya está cobrado o tiene un pago en curso en Mercado Pago.';
const ERROR_SERVIDOR = 'Ocurrió un error en el servidor. Intentá de nuevo más tarde.';

// Prefijos que agrega GlobalExcepcionHandler delante del mensaje de la regla de negocio
const PREFIJOS = [
  'Los datos son inválidos: ',
  'No se puede realizar esta acción: ',
  'La entidad ya existe: ',
  'La entidad no fue encontrada: ',
];
// Errores de validación de campos (MethodArgumentNotValidException): nombres internos, no sirven al usuario
const VALIDACION_CAMPOS = /^Datos inválidos:/;

function sinPrefijo(mensaje: string): string {
  const prefijo = PREFIJOS.find((p) => mensaje.startsWith(p));
  return prefijo ? mensaje.slice(prefijo.length) : mensaje;
}

/**
 * Mensaje para el usuario a partir de un error del backend de pedidos.
 * Devuelve '' ante un 401: la sesión vencida ya la avisa errorInterceptor.
 */
export function mensajeErrorPedido(e: HttpErrorResponse, accion: AccionPedido): string {
  if (e.status === 401) return '';
  if (e.status === 0) return mensajeAmigable(e, '');
  if (e.status === 403) return SIN_PERMISO;
  if (e.status === 404) return NO_ENCONTRADO[accion];
  if (e.status >= 500) return ERROR_SERVIDOR;

  const original = String(e.error?.message ?? '');
  const respaldo = e.status === 409 && accion === 'cobrar' ? YA_COBRADO : RESPALDO[accion];
  if (!original || VALIDACION_CAMPOS.test(original)) return respaldo;
  const mensaje = sinPrefijo(original);
  // mensajeAmigable descarta los mensajes técnicos (SQL, excepciones) y usa el respaldo
  return mensajeAmigable(new HttpErrorResponse({ status: e.status, error: { message: mensaje } }), respaldo);
}

/** Muestra el error en shared/mensaje-dialog. Ante un 401 no muestra nada. */
@Service()
export class ErroresPedido {
  private readonly dialogos = inject(Dialogos);

  async mostrar(e: HttpErrorResponse, accion: AccionPedido): Promise<void> {
    const mensaje = mensajeErrorPedido(e, accion);
    if (!mensaje) return;
    await this.dialogos.avisar('error', TITULO_ERROR_PEDIDO[accion], mensaje);
  }
}
