package com.Gestion.MiBalnearioGestion.Reservas.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo con el que el personal da por resuelto un aviso "Requiere revisión" de una reserva. */
public record ResolverRevisionDTO(
        @NotBlank(message = "El motivo es obligatorio")
        @Size(min = 5, max = 300, message = "El motivo debe tener entre 5 y 300 caracteres")
        String motivo
) {}
