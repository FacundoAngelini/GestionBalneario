package com.Gestion.MiBalnearioGestion.Reservas.Tareas;

import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaServicio;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Vence las reservas pendientes que no se pagaron a tiempo:
 * - pago online: a los 15 minutos de creadas (ADR 0001);
 * - pago en el balneario: al terminar el día de inicio, si el cliente no se presentó (ADR 0007).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservaLimpiezaScheduler {

    private final ReservaRepository reservaRepositorio;
    private final IReservaServicio reservaServicio;

    // Sin transacción propia: cada vencimiento corre en la suya y relee la reserva bloqueada,
    // así no se vence una reserva que se cobró mientras corría esta tarea.
    @Scheduled(fixedDelay = 60000)
    public void limpiarReservasExpiradas() {
        LocalDateTime limiteOnline = LocalDateTime.now().minusMinutes(ReservaServicio.MINUTOS_PAGO_ONLINE);
        List<ReservaEntity> online = reservaRepositorio
                .pendientesOnlineCreadasAntesDe(EReservaEstado.PENDIENTE, limiteOnline);
        List<ReservaEntity> enBalneario = reservaRepositorio
                .pendientesEnBalnearioConInicioAntesDe(EReservaEstado.PENDIENTE, LocalDate.now());

        online.forEach(this::vencer);
        enBalneario.forEach(this::vencer);
    }

    private void vencer(ReservaEntity reserva) {
        try {
            reservaServicio.cancelarReservaPorExpiracion(reserva.getPublicId());
            log.info("Reserva {} vencida por falta de pago", reserva.getPublicId());
        } catch (Exception e) {
            log.error("Error al vencer la reserva {}: {}", reserva.getPublicId(), e.getMessage());
        }
    }
}
