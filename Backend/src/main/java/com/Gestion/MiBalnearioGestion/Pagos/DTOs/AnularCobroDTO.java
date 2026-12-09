package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnularCobroDTO(
        @NotBlank(message = "El motivo es obligatorio")
        @Size(min = 5, max = 300, message = "El motivo debe tener entre 5 y 300 caracteres")
        String motivo,
        @Schema(description = "true si hay que devolverle el dinero al cliente: el cobro queda en pagos a devolver (C.6d). "
                + "Por defecto false (por ejemplo, se corrige un cobro registrado por error).")
        Boolean devolverDinero
) {
    /** Sin el campo (clientes viejos) es false. */
    public boolean conDevolucion() {
        return Boolean.TRUE.equals(devolverDinero);
    }
}
