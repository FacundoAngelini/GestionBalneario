package com.Gestion.MiBalnearioGestion.Clientes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Baja de la cuenta pedida por el propio cliente")
public record BajaPropiaDTO(
        @NotBlank(message = "El motivo es obligatorio") @Size(min = 5, max = 300, message = "El motivo debe tener entre 5 y 300 caracteres") @Schema(description = "Motivo, de 5 a 300 caracteres", example = "Ya no uso el servicio") String motivo
) {}