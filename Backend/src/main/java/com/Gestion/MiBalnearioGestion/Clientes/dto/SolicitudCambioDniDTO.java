package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

/** La solicitud de cambio de DNI vista por el propio cliente (G.3): sin fotos ni datos de quien la revisó. */
@Schema(description = "Solicitud de cambio de DNI como la ve el propio cliente. Sin fotos ni datos de quien la revisó")
public record SolicitudCambioDniDTO(
        @Schema(description = "UUID público de la solicitud") UUID publicId,
        @Schema(description = "Estado de la solicitud") EEstadoSolicitud estado,
        @Schema(description = "DNI pedido", example = "30111222") Integer dniSolicitado,
        @Schema(description = "Cuándo se pidió") LocalDateTime fechaSolicitud,
        @Schema(description = "Cuándo se resolvió; null si está pendiente") LocalDateTime fechaResolucion,
        @Schema(description = "Motivo del rechazo; null si no fue rechazada") String motivoRechazo
) {}
