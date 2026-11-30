package com.Gestion.MiBalnearioGestion.Common.Notificaciones;

/**
 * Un envío pendiente: una descripción (para los logs) y la acción a ejecutar
 * cuando la transacción se confirme.
 */
public record NotificacionEvento(String descripcion, Runnable accion) {
}