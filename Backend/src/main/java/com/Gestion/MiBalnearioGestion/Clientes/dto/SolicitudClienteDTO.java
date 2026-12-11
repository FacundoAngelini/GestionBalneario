package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ETipoSolicitud;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Una solicitud para la pantalla del personal. El revisor es el nombre del empleado o, si no tiene ficha, su usuario.
 * Cambio de DNI (G.3): dniSolicitado es el número pedido; tieneFotos indica si las fotos se pueden pedir
 * (solo mientras está pendiente: al resolverla se borran). Las fotos nunca viajan en este DTO.
 * Cancelación de una reserva (ADR 0017): reserva trae sus datos; en los otros tipos es null.
 */
public record SolicitudClienteDTO(
        UUID publicId,
        ETipoSolicitud tipo,
        EEstadoSolicitud estado,
        LocalDateTime fechaSolicitud,
        String comentario,
        UUID clientePublicId,
        String clienteNombre,
        String clienteApellido,
        int dni,
        String email,
        String nombreUsuario,
        boolean clienteActivo,
        LocalDateTime fechaResolucion,
        String revisor,
        String motivoRechazo,
        Integer dniSolicitado,
        boolean tieneFotos,
        SolicitudReservaDTO reserva
) {}
