package com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum;

/** Estado de un pago a devolver: la devolución se hace a mano (panel de Mercado Pago o caja) y acá queda registrada. */
public enum EEstadoDevolucion {
    /** Todavía no se devolvió. */
    PENDIENTE,
    /** ADMIN o GERENTE registró la devolución (fecha, monto, motivo y quién). */
    DEVUELTO
}
