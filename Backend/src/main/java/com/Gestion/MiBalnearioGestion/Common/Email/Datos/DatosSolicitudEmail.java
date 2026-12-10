package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

/** Datos de los mails de solicitudes (reactivación rechazada; cambio de DNI aprobado o rechazado). El motivo lo escribió el personal para el cliente; null al aprobar. */
public record DatosSolicitudEmail(
        String email,
        String nombre,
        String nombreUsuario,
        String motivo
) {
}
