package com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum;

/** Por qué un pago quedó registrado para devolver. */
public enum EMotivoDevolucion {
    /** El pedido o la reserva ya estaba pagado (online con otro id, o cobrado en el mostrador). */
    SEGUNDO_PAGO,
    /** El monto o la moneda no coinciden con lo que se cobraba. */
    MONTO_NO_COINCIDE,
    /** La referencia externa no corresponde a un pago online de una reserva o de un pedido. */
    REFERENCIA_NO_COINCIDE,
    /**
     * Llegó con la reserva ya cancelada, vencida o rechazada, o con el pedido ya cancelado (por ejemplo, el
     * scheduler venció el plazo mientras el cliente pagaba). No se reactiva nada y se avisa al gerente.
     */
    PAGO_TARDIO,
    /**
     * Se canceló un pedido ya cobrado (cancelar-pagado), online o en el mostrador. Se devuelve desde Mercado Pago
     * o en caja, según el método de pago (C.6).
     */
    CANCELACION_PEDIDO_PAGADO,
    /**
     * Se anuló el cobro de una reserva indicando que hay que devolver el dinero (anular cobro con devolverDinero,
     * C.6d). Ojo: la columna es ENUM nativo de MySQL; ver el SQL en el ADR 0008.
     */
    COBRO_RESERVA_ANULADO
}
