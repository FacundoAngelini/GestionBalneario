package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Webhook de Mercado Pago con el pago aprobado de una reserva: solo confirma una reserva que sigue pendiente;
 * un pago tardío no revive una reserva cancelada, vencida o rechazada, y queda marcado para devolver.
 * Sin base de datos ni Mercado Pago: todo es falso.
 */
@ExtendWith(MockitoExtension.class)
class PagoServiceWebhookReservaTest {

    @Mock private IPagoRepository pagoRepository;
    @Mock private ITicketRepository ticketRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private EmailService emailService;
    @Mock private Notificador notificador;
    @Mock private IPedidoRepository pedidoRepository;
    @Mock private PagoMapper pagoMapper;
    @Mock private MercadoPagoService mercadoPagoService;
    @Mock private ReservaAuditoriaServicio auditoria;
    @Mock private EntityManager entityManager;
    @Mock private IPagoADevolverRepository pagoADevolverRepository;

    @InjectMocks private PagoService pagoService;

    @Test
    void unPagoAprobadoConfirmaUnaReservaPendiente() {
        PagoReservaEntity pago = pagoDe(EReservaEstado.PENDIENTE, EestadoPago.PENDIENTE);
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(t -> t.getArgument(0));

        procesar(pago);

        ReservaEntity reserva = pago.getReserva();
        verify(entityManager).refresh(reserva, LockModeType.PESSIMISTIC_WRITE);
        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        assertEquals(EestadoPago.PAGADO, pago.getEestadoPago());
        verify(mercadoPagoService).invalidarPreferenciaPago(eq("pref-1"), any());
        verify(notificador).despuesDelCommit(eq("pago de reserva confirmado"), any());
        assertEquals("123", pago.getPaymentIdMp());
        assertCobroOnlineRegistrado(pago);
        verify(auditoria, never()).marcarParaRevisar(any(), any());
        verify(pagoADevolverRepository, never()).save(any());
    }

    @Test
    void unPagoTardioNoReviveUnaReservaCanceladaYQuedaParaDevolver() {
        PagoReservaEntity pago = pagoDe(EReservaEstado.CANCELADA, EestadoPago.RECHAZADO);
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(t -> t.getArgument(0));

        procesar(pago);

        ReservaEntity reserva = pago.getReserva();
        assertEquals(EReservaEstado.CANCELADA, reserva.getEstadoReserva());
        // La plata entró: el pago queda registrado con su ticket, para anularlo al devolverlo
        assertEquals(EestadoPago.PAGADO, pago.getEestadoPago());
        verify(ticketRepository).save(any(TicketEntity.class));
        assertEquals("123", pago.getPaymentIdMp());
        assertCobroOnlineRegistrado(pago);
        verify(reservaRepository, never()).save(any());
        verify(auditoria).marcarParaRevisar(eq(reserva), contains("devolver"));
        verifyNoInteractions(notificador);
    }

    @Test
    void unPagoOnlineDeUnaReservaYaCobradaEnElMostradorNoSeRegistraDosVeces() {
        // Al releer bloqueado, el pago ya figura PAGADO (se cobró en el mostrador mientras tanto)
        PagoReservaEntity pago = pagoDe(EReservaEstado.CONFIRMADA, EestadoPago.PAGADO);

        procesar(pago);

        verify(ticketRepository, never()).save(any());
        verify(pagoRepository, never()).save(any());
        verify(pagoADevolverRepository).save(argThat((PagoADevolverEntity d) ->
                d.getMotivo() == EMotivoDevolucion.SEGUNDO_PAGO && "123".equals(d.getPaymentIdMp())));
        verify(auditoria).marcarParaRevisar(eq(pago.getReserva()), contains("devolver"));
        verifyNoInteractions(notificador);
        // El segundo pago va a pagos_a_devolver: el cobro de la reserva no cambia
        assertNull(pago.getFechaHoraCobro());
        assertNull(pago.getCobradoPor());
    }

    /** El cobro online queda con hora (la del aviso) y responsable "Mercado Pago (online)". */
    private static void assertCobroOnlineRegistrado(PagoReservaEntity pago) {
        assertEquals(PagoService.COBRADO_POR_ONLINE, pago.getCobradoPor());
        assertEquals("Mercado Pago (online)", pago.getCobradoPor());
        LocalDateTime cobro = pago.getFechaHoraCobro();
        assertTrue(cobro != null && !cobro.isBefore(LocalDateTime.now().minusMinutes(1)) && !cobro.isAfter(LocalDateTime.now()),
                "fechaHoraCobro debe ser el momento del aviso: " + cobro);
    }

    /** Simula el aviso de Mercado Pago: pago 123 aprobado por $15000 ARS con la referencia de este pago. */
    private void procesar(PagoReservaEntity pago) {
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        pagoService.procesarPagoConsultado(new MercadoPagoService.PagoMP(
                "123", "approved", pago.getPublicId().toString(), BigDecimal.valueOf(15000.0), "ARS"));
    }

    private PagoReservaEntity pagoDe(EReservaEstado estadoReserva, EestadoPago estadoPago) {
        ReservaEntity reserva = ReservaEntity.builder()
                .publicId(UUID.randomUUID())
                .estadoReserva(estadoReserva)
                .montoTotal(15000.0)
                .fechaInicio(LocalDate.now())
                .fechaFin(LocalDate.now())
                .fechaCreacion(LocalDateTime.now().minusMinutes(5))
                .cliente(ClienteEntity.builder().nombre("Cliente").email("cliente@ejemplo.test").build())
                .recursos(new ArrayList<>())
                .build();
        PagoReservaEntity pago = PagoReservaEntity.builder()
                .publicId(UUID.randomUUID())
                .monto(15000.0)
                .eestadoPago(estadoPago)
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .preferenceIdMp("pref-1")
                .reserva(reserva)
                .build();
        reserva.setPagosReservaaa(pago);
        return pago;
    }
}
