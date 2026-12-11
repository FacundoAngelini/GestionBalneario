package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Common.Validacion.TelefonoValido;
import com.Gestion.MiBalnearioGestion.Empleados.DTO.CredencialInicialDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/** Alta de un cliente en el mostrador: sus datos y la cuenta de acceso con contraseña provisoria. */
@Schema(description = "Alta de un cliente en el mostrador")
public record ClienteAltaDTO(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 50, message = "El nombre admite hasta 50 caracteres")
        @Schema(description = "Nombre, hasta 50 caracteres", example = "Juan") String nombre,

        @NotBlank(message = "El apellido es obligatorio")
        @Size(max = 50, message = "El apellido admite hasta 50 caracteres")
        @Schema(description = "Apellido, hasta 50 caracteres", example = "Pérez") String apellido,

        @NotNull(message = "El DNI es obligatorio")
        @Min(value = 1_000_000, message = "El DNI no es válido")
        @Max(value = 99_999_999, message = "El DNI no es válido")
        @Schema(description = "DNI, sin puntos", example = "30111222") Integer dni,

        @NotBlank(message = "El email es obligatorio")
        @Email(regexp = "[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,3}", message = "El email tiene un formato inválido")
        @Size(max = 75, message = "El email no puede contener mas de 75 caracteres")
        @Schema(description = "Email, en minúsculas", example = "juan.perez@example.com") String email,

        @NotBlank(message = "El teléfono es obligatorio")
        @TelefonoValido
        @Schema(description = "Teléfono con código de país, solo números", example = "542235123456") String telefono,

        @Valid
        @NotNull(message = "La cuenta de acceso es obligatoria")
        @Schema(description = "Usuario y contraseña provisoria") CredencialInicialDTO credencial
) {}