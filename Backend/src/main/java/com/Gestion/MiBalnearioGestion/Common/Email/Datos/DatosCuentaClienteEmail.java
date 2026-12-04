package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

/**
 * Datos de los mails de baja y reactivación de la cuenta de un cliente.
 * El motivo no viaja: queda solo en el historial de la ficha.
 */
public record DatosCuentaClienteEmail(
        String email,
        String nombre,
        String nombreUsuario
) {
}
