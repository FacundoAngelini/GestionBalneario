package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

/** Datos del mail de solicitud de reactivación rechazada. El motivo es el que escribió el personal para el cliente. */
public record DatosSolicitudEmail(
        String email,
        String nombre,
        String nombreUsuario,
        String motivo
) {
}
