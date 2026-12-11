package com.Gestion.MiBalnearioGestion.Clientes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Pedido público de reactivación: exige las credenciales de la cuenta dada de baja. */
@Schema(description = "Pedido público de reactivación. Exige las credenciales de la cuenta dada de baja")
public record SolicitudReactivacionDTO(
        @NotBlank(message = "El usuario no puede estar vacío")
        @Schema(description = "Usuario de la cuenta", example = "juan.perez") String nombreUsuario,

        @NotBlank(message = "La contraseña no puede estar vacía")
        @Schema(description = "Contraseña de la cuenta") String contrasenia,

        @Size(max = 300, message = "El comentario puede tener hasta 300 caracteres")
        @Schema(description = "Comentario opcional, hasta 300 caracteres") String comentario
) {
    @Override
    public String toString() {
        // La contraseña nunca sale en un log
        return "SolicitudReactivacionDTO[nombreUsuario=" + nombreUsuario + "]";
    }
}
