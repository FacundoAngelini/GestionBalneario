package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;

import java.time.LocalDateTime;
import java.util.UUID;

/** La solicitud de cambio de DNI vista por el propio cliente (G.3): sin fotos ni datos de quien la revisó. */
public record SolicitudCambioDniDTO(
        UUID publicId,
        EEstadoSolicitud estado,
        Integer dniSolicitado,
        LocalDateTime fechaSolicitud,
        LocalDateTime fechaResolucion,
        String motivoRechazo
) {}
