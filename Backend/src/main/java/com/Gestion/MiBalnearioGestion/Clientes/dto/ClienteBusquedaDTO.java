package com.Gestion.MiBalnearioGestion.Clientes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Datos mínimos para identificar a un cliente en el mostrador (sin email ni teléfono). */
@Schema(description = "Datos mínimos para identificar a un cliente en el mostrador")
public record ClienteBusquedaDTO(@Schema(description = "UUID público del cliente", example = "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d") UUID publicId, String nombre, String apellido, @Schema(description = "DNI", example = "30111222") Integer dni, @Schema(description = "false si la cuenta está dada de baja") boolean activo) {}