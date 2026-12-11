package com.Gestion.MiBalnearioGestion.Clientes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Rechazo de una solicitud")
public record RechazoSolicitudDTO(
        @NotBlank(message = "El motivo es obligatorio")
        @Size(min = 5, max = 300, message = "El motivo debe tener entre 5 y 300 caracteres")
        @Schema(description = "Motivo, de 5 a 300 caracteres. El cliente lo recibe por mail", example = "La foto del dorso no se lee") String motivo
) {}
