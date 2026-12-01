package com.Gestion.MiBalnearioGestion.Common.Notificaciones;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
public class NotificacionListener {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alConfirmarse(NotificacionEvento evento) {
        log.info("NOTIF despachando tras el commit: '{}'", evento.descripcion());
        try {
            evento.accion().run();
        } catch (Exception e) {
            log.error("No se pudo despachar la notificación '{}'", evento.descripcion(), e);
        }
    }
}