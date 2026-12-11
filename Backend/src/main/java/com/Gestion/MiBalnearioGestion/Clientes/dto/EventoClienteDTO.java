package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EAccionCliente;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "Un movimiento del historial de un cliente")
public record EventoClienteDTO(
        UUID publicId, @Schema(description = "Qué se hizo") EAccionCliente accion, @Schema(description = "Usuario que lo hizo") String usuario, @Schema(description = "Nombre del empleado; null si no tiene ficha") String empleado,
        @Schema(description = "Cuándo se hizo") LocalDateTime fecha, @Schema(description = "Motivo, si la acción lo pide") String motivo, @Schema(description = "Detalle del cambio") String detalle) {}