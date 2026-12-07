package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

import java.time.LocalDateTime;
import java.util.UUID;

/** Datos del cobro presencial de una reserva (todo ya calculado, sin relaciones lazy). */
public record DatosCobroEmail(
        UUID ticket,
        LocalDateTime fecha,
        double subtotal,
        double descuentoPorcentaje,
        double montoCobrado,
        String medioPago,
        boolean confirmoReserva
) {
}