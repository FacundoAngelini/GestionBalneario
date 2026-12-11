package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La reserva de una solicitud de cancelación, para quien la revisa. Mientras está pendiente, cocherasAsociadas son
 * las que se cancelarían con ella y monto es todo lo que quedaría para devolver; resuelta, monto es lo que se pagó
 * por la reserva.
 */
public record SolicitudReservaDTO(
        UUID publicId,
        EReservaEstado estado,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        List<String> recursos,
        List<String> cocherasAsociadas,
        double monto,
        MetodoPago metodoPago
) {}
