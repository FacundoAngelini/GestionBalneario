package com.Gestion.MiBalnearioGestion.Common.Notificaciones;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Notificador {

    private final ApplicationEventPublisher publisher;

    /** Programa un envío que se ejecuta recién cuando la transacción actual se confirma. */
    public void despuesDelCommit(String descripcion, Runnable accion) {
        publisher.publishEvent(new NotificacionEvento(descripcion, accion));
    }
}