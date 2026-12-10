package com.Gestion.MiBalnearioGestion.Reservas.Entity;

public enum EAccionReserva {
    CREADA,
    CONFIRMADA,
    RECHAZADA,
    CANCELADA,
    VENCIDA,
    COBRO_REGISTRADO,
    COBRO_ANULADO,
    FINALIZADA,
    /** Algo que el personal tiene que revisar a mano (pago online tardío, cochera cobrada sin alojamiento). */
    REQUIERE_REVISION,
    /** El personal resolvió el aviso (con motivo). */
    REVISION_RESUELTA
}