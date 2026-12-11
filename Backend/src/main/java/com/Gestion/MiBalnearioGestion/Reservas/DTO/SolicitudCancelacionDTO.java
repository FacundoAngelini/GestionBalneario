package com.Gestion.MiBalnearioGestion.Reservas.DTO;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;

import java.time.LocalDateTime;

/** La solicitud de cancelación de una reserva, como la ve el cliente. Sin datos de quién la resolvió. */
public record SolicitudCancelacionDTO(
        EEstadoSolicitud estado,
        LocalDateTime fechaSolicitud,
        String motivoRechazo
) {}
