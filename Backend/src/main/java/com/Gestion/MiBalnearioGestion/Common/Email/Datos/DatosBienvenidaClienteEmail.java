package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

/**
 * Datos del mail de bienvenida de un cliente que se registró solo.
 * Nunca lleva la contraseña que viene en la solicitud de registro.
 */
public record DatosBienvenidaClienteEmail(
        String email,
        String nombre
) {
}
