package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

/**
 * Datos del mail de recuperación de contraseña
 */
public record DatosResetContraseniaEmail(
        String email,
        String nombreUsuario,
        String token
) {
}
