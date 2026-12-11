package com.Gestion.MiBalnearioGestion.Reservas.DTO;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** La solicitud de cancelación de una reserva, como la ve el cliente. Sin datos de quién la resolvió. */
@Schema(description = "Solicitud de cancelación de una reserva pagada, como la ve el cliente")
public record SolicitudCancelacionDTO(
        @Schema(description = "Estado de la solicitud") EEstadoSolicitud estado,
        @Schema(description = "Cuándo se pidió") LocalDateTime fechaSolicitud,
        @Schema(description = "Motivo del rechazo; null si no fue rechazada") String motivoRechazo
) {}
