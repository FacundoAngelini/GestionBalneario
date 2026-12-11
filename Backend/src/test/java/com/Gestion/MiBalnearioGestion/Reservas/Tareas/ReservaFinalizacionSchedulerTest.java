package com.Gestion.MiBalnearioGestion.Reservas.Tareas;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EAccionReserva;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** CONFIRMADA → FINALIZADA cuando termina el período. Sin base de datos. */
@ExtendWith(MockitoExtension.class)
class ReservaFinalizacionSchedulerTest {

    @Mock private ReservaRepository reservaRepository;
    @Mock private ReservaAuditoriaServicio auditoria;

    @InjectMocks private ReservaFinalizacionScheduler scheduler;

    @Test
    void finalizaLasConfirmadasQueTerminaronAntesDeHoyYDiceSiSeCobraron() {
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PAGADO).build();
        ReservaEntity cobrada = confirmada(pago);
        ReservaEntity sinCobrar = confirmada(null);
        when(reservaRepository.findByEstadoReservaAndFechaFinBefore(EReservaEstado.CONFIRMADA, LocalDate.now()))
                .thenReturn(List.of(cobrada, sinCobrar));

        scheduler.finalizarReservasTerminadas();

        assertEquals(EReservaEstado.FINALIZADA, cobrada.getEstadoReserva());
        assertEquals(EReservaEstado.FINALIZADA, sinCobrar.getEstadoReserva());
        verify(reservaRepository).save(cobrada);
        verify(reservaRepository).save(sinCobrar);
        verify(auditoria).registrar(cobrada, EAccionReserva.FINALIZADA, null, "Terminó el período");
        verify(auditoria).registrar(sinCobrar, EAccionReserva.FINALIZADA, null, "Terminó el período sin cobrarse");
    }

    @Test
    void sinReservasTerminadasNoTocaNada() {
        when(reservaRepository.findByEstadoReservaAndFechaFinBefore(EReservaEstado.CONFIRMADA, LocalDate.now()))
                .thenReturn(List.of());

        scheduler.finalizarReservasTerminadas();

        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(auditoria);
    }

    private ReservaEntity confirmada(PagoReservaEntity pago) {
        ReservaEntity reserva = ReservaEntity.builder()
                .publicId(UUID.randomUUID())
                .estadoReserva(EReservaEstado.CONFIRMADA)
                .fechaFin(LocalDate.now().minusDays(1))
                .pagosReservaaa(pago)
                .build();
        if (pago != null) pago.setReserva(reserva);
        return reserva;
    }
}
