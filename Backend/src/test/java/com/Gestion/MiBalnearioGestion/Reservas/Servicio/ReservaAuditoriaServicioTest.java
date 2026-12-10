package com.Gestion.MiBalnearioGestion.Reservas.Servicio;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EAccionReserva;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEventoEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaEventoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Un aviso "Requiere revisión" marca la reserva y queda en el historial. Sin base de datos. */
@ExtendWith(MockitoExtension.class)
class ReservaAuditoriaServicioTest {

    @Mock private ReservaEventoRepository repositorio;
    @Mock private ActorActual actorActual;

    @InjectMocks private ReservaAuditoriaServicio auditoria;

    @Test
    void marcarParaRevisarPoneLaMarcaYRegistraElAviso() {
        ReservaEntity reserva = ReservaEntity.builder().publicId(UUID.randomUUID()).build();
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("sistema", null));

        auditoria.marcarParaRevisar(reserva, "Devolver el pago");

        assertTrue(reserva.isRequiereRevision());
        ArgumentCaptor<ReservaEventoEntity> evento = ArgumentCaptor.forClass(ReservaEventoEntity.class);
        verify(repositorio).save(evento.capture());
        assertEquals(EAccionReserva.REQUIERE_REVISION, evento.getValue().getAccion());
        assertEquals("Devolver el pago", evento.getValue().getDetalle());
    }
}
