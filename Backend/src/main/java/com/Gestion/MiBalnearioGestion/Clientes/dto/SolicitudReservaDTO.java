package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La reserva de una solicitud de cancelación, para quien la revisa. Mientras está pendiente, cocherasAsociadas son
 * las que se cancelarían con ella y monto es todo lo que quedaría para devolver; resuelta, monto es lo que se pagó
 * por la reserva.
 */
@Schema(description = "Datos de la reserva de una solicitud de cancelación, para quien la revisa")
public record SolicitudReservaDTO(
        @Schema(description = "UUID público de la reserva") UUID publicId,
        EReservaEstado estado,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        @Schema(description = "Nombres de los recursos reservados") List<String> recursos,
        @Schema(description = "Mientras está pendiente: cocheras que se cancelarían con la reserva") List<String> cocherasAsociadas,
        @Schema(description = "Pendiente: total que quedaría para devolver. Resuelta: lo que se pagó por la reserva", example = "75000.0") double monto,
        @Schema(description = "Medio con el que se pagó") MetodoPago metodoPago
) {}
