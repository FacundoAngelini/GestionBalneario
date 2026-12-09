package com.Gestion.MiBalnearioGestion.Reservas.Tareas;

import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Vencimiento automático de reservas pendientes: online a los 15 minutos, en el balneario al terminar el día
 * de inicio. Sin base de datos: el repositorio y el servicio son falsos.
 */
@ExtendWith(MockitoExtension.class)
class ReservaLimpiezaSchedulerTest {

    @Mock private ReservaRepository reservaRepository;
    @Mock private IReservaServicio reservaServicio;

    @InjectMocks private ReservaLimpiezaScheduler scheduler;

    @Test
    void buscaLasOnlineConMasDe15MinutosYLasDelBalnearioConInicioAnteriorAHoy() {
        when(reservaRepository.pendientesOnlineCreadasAntesDe(any(), any())).thenReturn(List.of());
        when(reservaRepository.pendientesEnBalnearioConInicioAntesDe(any(), any())).thenReturn(List.of());

        scheduler.limpiarReservasExpiradas();

        // El límite online es "ahora menos 15 minutos"
        ArgumentCaptor<LocalDateTime> limite = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(reservaRepository).pendientesOnlineCreadasAntesDe(eq(EReservaEstado.PENDIENTE), limite.capture());
        long minutos = Duration.between(limite.getValue(), LocalDateTime.now()).toMinutes();
        assertTrue(minutos >= 14 && minutos <= 15, "límite online de 15 minutos, fue " + minutos);
        // Las del balneario vencen recién cuando terminó el día de inicio: fechaInicio < hoy
        verify(reservaRepository).pendientesEnBalnearioConInicioAntesDe(EReservaEstado.PENDIENTE, LocalDate.now());
        verifyNoInteractions(reservaServicio);
    }

    @Test
    void venceCadaReservaEncontradaPorSeparado() {
        UUID online = UUID.randomUUID();
        UUID balneario = UUID.randomUUID();
        when(reservaRepository.pendientesOnlineCreadasAntesDe(any(), any()))
                .thenReturn(List.of(ReservaEntity.builder().publicId(online).build()));
        when(reservaRepository.pendientesEnBalnearioConInicioAntesDe(any(), any()))
                .thenReturn(List.of(ReservaEntity.builder().publicId(balneario).build()));

        scheduler.limpiarReservasExpiradas();

        verify(reservaServicio).cancelarReservaPorExpiracion(online);
        verify(reservaServicio).cancelarReservaPorExpiracion(balneario);
    }

    @Test
    void unErrorEnUnaReservaNoFrenaLasDemas() {
        UUID falla = UUID.randomUUID();
        UUID sigue = UUID.randomUUID();
        when(reservaRepository.pendientesOnlineCreadasAntesDe(any(), any())).thenReturn(List.of());
        when(reservaRepository.pendientesEnBalnearioConInicioAntesDe(any(), any())).thenReturn(List.of(
                ReservaEntity.builder().publicId(falla).build(),
                ReservaEntity.builder().publicId(sigue).build()));
        doThrow(new RuntimeException("falla")).when(reservaServicio).cancelarReservaPorExpiracion(falla);

        scheduler.limpiarReservasExpiradas();

        verify(reservaServicio).cancelarReservaPorExpiracion(sigue);
        assertEquals(2, mockingDetails(reservaServicio).getInvocations().size());
    }
}
