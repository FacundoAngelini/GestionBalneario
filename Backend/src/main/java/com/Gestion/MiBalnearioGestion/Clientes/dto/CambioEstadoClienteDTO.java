package com.Gestion.MiBalnearioGestion.Clientes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Baja o reactivación de un cliente")
public record CambioEstadoClienteDTO(
        @NotNull(message = "Indicá si la cuenta queda activa o dada de baja")
        @Schema(description = "true reactiva la cuenta; false la da de baja", example = "false") Boolean activo,

        @NotBlank(message = "El motivo es obligatorio")
        @Size(min = 5, max = 300, message = "El motivo debe tener entre 5 y 300 caracteres")
        @Schema(description = "Motivo, de 5 a 300 caracteres", example = "Pedido del cliente por teléfono") String motivo
) {}