package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

/**
 * Datos de los mails de la cuenta de un empleado: alta, baja, reactivación y cambio de estado.
 * Ni el motivo ni la contraseña viajan: el motivo queda solo en el historial de la ficha.
 */
public record DatosEmpleadoEmail(
        String email,
        String nombre,
        String nombreUsuario,
        String funcion,
        String sector
) {
}
