package com.Gestion.MiBalnearioGestion.Common.Email.Datos;


import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;

import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * "Foto" de una reserva con todo lo que necesitan los mails.
 * Son datos simples: no hay relaciones lazy que puedan fallar en otro hilo.
 */
public record DatosReservaEmail(
        String clienteNombre,
        String clienteEmail,
        UUID codigo,
        String estado,
        double montoTotal,
        LocalDate desde,
        LocalDate hasta,
        String recursos
) {

    /** Llamar SIEMPRE dentro de la transacción: acá se leen cliente y recursos (lazy). */
    public static DatosReservaEmail de(ReservaEntity reserva) {
        return new DatosReservaEmail(
                reserva.getCliente().getNombre(),
                reserva.getCliente().getEmail(),
                reserva.getPublicId(),
                String.valueOf(reserva.getEstadoReserva()),
                reserva.getMontoTotal(),
                reserva.getFechaInicio(),
                reserva.getFechaFin(),
                reserva.getRecursos().stream()
                        .map(RecursoEntity::getNombre)
                        .collect(Collectors.joining(", ")));
    }
}