package com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Solicitud pública para recibir por mail el nombre de usuario asociado a un email")
public record UsuarioOlvidadoDTO(

        @Schema(description = "Email registrado del cliente o empleado", example = "mgomez@example.com")
        @NotBlank(message = "El email no puede estar vacío")
        @Email(message = "El email no tiene un formato válido")
        String email
) {}
