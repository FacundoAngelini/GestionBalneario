// Límites de ConfiguracionPagoService.actualizarDescuentoEfectivo (backend)
export const MIN_DESCUENTO_EFECTIVO = 0;
export const MAX_DESCUENTO_EFECTIVO = 50;

/** GET y PUT /configuracion/pagos. */
export interface ConfiguracionPago {
  descuentoEfectivo: number;
}

/** Lo que se cobra en efectivo con ese descuento: mismo redondeo que el backend (ReservaCobroServicio). */
export const montoConDescuento = (total: number, porcentaje: number): number =>
  Math.round(total * (1 - porcentaje / 100) * 100) / 100;

/** Error del porcentaje con las mismas reglas que el backend; null si es válido. */
export function errorDescuento(valor: number | null | undefined): string | null {
  if (valor === null || valor === undefined || Number.isNaN(valor)) return 'El descuento es obligatorio.';
  if (valor < MIN_DESCUENTO_EFECTIVO || valor > MAX_DESCUENTO_EFECTIVO)
    return `El descuento debe estar entre ${MIN_DESCUENTO_EFECTIVO} y ${MAX_DESCUENTO_EFECTIVO} %.`;
  return null;
}
