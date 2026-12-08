package com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum;

/** Por qué un pago aprobado de Mercado Pago quedó registrado para devolver en lugar de aplicarse. */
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
    PAGO_TARDIO
}
