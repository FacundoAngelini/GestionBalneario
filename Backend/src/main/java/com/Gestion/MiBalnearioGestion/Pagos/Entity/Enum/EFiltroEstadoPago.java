package com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum;

/**
 * Estado por el que se filtra el listado de pagos (C.7). Mezcla el estado del pago con su devolución:
 * "a devolver" y "devuelto" no son estados del pago, salen de pagos_a_devolver.
 */
public enum EFiltroEstadoPago {
    /** PAGADO. */
    APROBADO,
    /** PENDIENTE o EN_PROCESO. */
    PENDIENTE,
    ANULADO,
    RECHAZADO,
    /** Tiene al menos un pago a devolver PENDIENTE (puede ser otro cobro de Mercado Pago de la misma reserva o pedido). */
    A_DEVOLVER,
    /** Tiene pagos a devolver y todos están DEVUELTO. */
    DEVUELTO
}
