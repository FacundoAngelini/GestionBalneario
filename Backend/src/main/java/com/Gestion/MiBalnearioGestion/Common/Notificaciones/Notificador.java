package com.Gestion.MiBalnearioGestion.Common.Notificaciones;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class Notificador {

    private final ApplicationEventPublisher publisher;

    /** Programa un envío que se ejecuta recién cuando la transacción actual se confirma. */
    public void despuesDelCommit(String descripcion, Runnable accion) {
        log.info("NOTIF programada: '{}'", descripcion);
        publisher.publishEvent(new NotificacionEvento(descripcion, accion));
    }
}