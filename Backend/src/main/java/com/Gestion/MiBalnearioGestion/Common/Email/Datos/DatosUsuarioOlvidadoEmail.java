package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

/**
 * Datos del mail "olvidé mi usuario"
 */
public record DatosUsuarioOlvidadoEmail(
        String email,
        String nombre,
        String nombreUsuario
) {
}
