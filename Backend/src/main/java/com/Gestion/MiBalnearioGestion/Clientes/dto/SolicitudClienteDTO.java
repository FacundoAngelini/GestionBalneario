package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ETipoSolicitud;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Una solicitud para la pantalla del personal. El revisor es el nombre del empleado o, si no tiene ficha, su usuario.
 * Cambio de DNI (G.3): dniSolicitado es el número pedido; tieneFotos indica si las fotos se pueden pedir
 * (solo mientras está pendiente: al resolverla se borran). Las fotos nunca viajan en este DTO.
 * Cancelación de una reserva (ADR 0017): reserva trae sus datos; en los otros tipos es null.
 */
@Schema(description = "Solicitud de un cliente, para la pantalla del personal")
public record SolicitudClienteDTO(
        @Schema(description = "UUID público de la solicitud") UUID publicId,
        @Schema(description = "Tipo de solicitud") ETipoSolicitud tipo,
        @Schema(description = "Estado de la solicitud") EEstadoSolicitud estado,
        @Schema(description = "Cuándo se pidió") LocalDateTime fechaSolicitud,
        @Schema(description = "Comentario opcional del cliente") String comentario,
        @Schema(description = "UUID público del cliente", example = "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d") UUID clientePublicId,
        String clienteNombre,
        String clienteApellido,
        @Schema(description = "DNI actual del cliente", example = "30111222") int dni,
        String email,
        String nombreUsuario,
        @Schema(description = "false si la cuenta está dada de baja") boolean clienteActivo,
        @Schema(description = "Cuándo se resolvió; null si está pendiente") LocalDateTime fechaResolucion,
        @Schema(description = "Nombre del empleado que la resolvió o, si no tiene ficha, su usuario") String revisor,
        @Schema(description = "Motivo del rechazo; null si no fue rechazada") String motivoRechazo,
        @Schema(description = "Solo cambio de DNI: número pedido", example = "30222333") Integer dniSolicitado,
        @Schema(description = "Solo cambio de DNI: true mientras las fotos se pueden ver (se borran al resolver)") boolean tieneFotos,
        @Schema(description = "Solo cancelación de reserva: sus datos; null en los otros tipos") SolicitudReservaDTO reserva
) {}
