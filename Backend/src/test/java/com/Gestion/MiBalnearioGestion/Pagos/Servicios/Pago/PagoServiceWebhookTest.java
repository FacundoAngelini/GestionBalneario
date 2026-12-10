package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPagoADevolverEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EEstadoEmpleado;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EtipoRol;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.MercadoPagoException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService.PagoMP;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Webhook de Mercado Pago (paso C.3): idempotencia por id de pago, segundo pago "a devolver" y
 * validación de monto, moneda y referencia externa. Mercado Pago simulado: el pago llega ya consultado
 * ({@link PagoMP}) y {@link MercadoPagoService} es un mock. Sin base de datos.
 */
@ExtendWith(MockitoExtension.class)
class PagoServiceWebhookTest {

    private static final double TOTAL = 15000.0;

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
    @Mock private EmpleadosRepositorio empleadosRepositorio;

    @InjectMocks private PagoService pagoService;

    // ---- Consulta a Mercado Pago ----

    @Test
    void elWebhookConsultaElPagoAMercadoPagoYNoConfiaEnElAviso() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.PENDIENTE, EestadoPago.PENDIENTE);
        when(mercadoPagoService.consultarPago("555")).thenReturn(aprobado("555", pago.getPublicId(), TOTAL));
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(t -> t.getArgument(0));

        pagoService.procesarNotificacionPago("555");

        verify(mercadoPagoService).consultarPago("555");
        assertEquals("555", pago.getPaymentIdMp());
        assertEquals(EReservaEstado.CONFIRMADA, pago.getReserva().getEstadoReserva());
    }

    @Test
    void unPagoNoAprobadoNoRegistraNada() {
        pagoService.procesarPagoConsultado(new PagoMP("555", "rejected", UUID.randomUUID().toString(),
                BigDecimal.valueOf(TOTAL), "ARS"));

        verifyNoInteractions(pagoRepository, pagoADevolverRepository, ticketRepository, notificador, auditoria);
    }

    // ---- Idempotencia ----

    @Test
    void unIdYaRegistradoEnUnPagoSeIgnora() {
        when(pagoRepository.existsByPaymentIdMp("555")).thenReturn(true);

        pagoService.procesarPagoConsultado(aprobado("555", UUID.randomUUID(), TOTAL));

        verify(pagoRepository, never()).findByPublicId(any());
        verify(pagoRepository, never()).save(any());
        verify(pagoADevolverRepository, never()).save(any());
        verifyNoInteractions(ticketRepository, notificador, auditoria, entityManager);
    }

    @Test
    void unIdYaRegistradoComoADevolverSeIgnora() {
        when(pagoADevolverRepository.existsByPaymentIdMp("555")).thenReturn(true);

        pagoService.procesarPagoConsultado(aprobado("555", UUID.randomUUID(), TOTAL));

        verify(pagoRepository, never()).findByPublicId(any());
        verify(pagoADevolverRepository, never()).save(any());
        verifyNoInteractions(ticketRepository, notificador, auditoria, entityManager);
    }

    @Test
    void unAvisoDelMismoPagoRegistradoMientrasSeEsperabaElBloqueoSeIgnora() {
        // Al releer bloqueado, otro aviso del mismo pago ya lo registró
        PagoReservaEntity pago = pagoReserva(EReservaEstado.CONFIRMADA, EestadoPago.PAGADO);
        pago.setPaymentIdMp("555");
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("555", pago.getPublicId(), TOTAL));

        verify(pagoADevolverRepository, never()).save(any());
        verifyNoInteractions(ticketRepository, notificador, auditoria);
    }

    @Test
    void unReintentoDelMismoPagoNoDuplicaElCobroNiElTicketNiElMail() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.PENDIENTE, EestadoPago.PENDIENTE);
        when(mercadoPagoService.consultarPago("555")).thenReturn(aprobado("555", pago.getPublicId(), TOTAL));
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(pagoRepository.existsByPaymentIdMp("555")).thenAnswer(i -> "555".equals(pago.getPaymentIdMp()));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(t -> t.getArgument(0));

        pagoService.procesarNotificacionPago("555");
        pagoService.procesarNotificacionPago("555");

        assertEquals(EReservaEstado.CONFIRMADA, pago.getReserva().getEstadoReserva());
        verify(pagoRepository, times(1)).save(any());
        verify(ticketRepository, times(1)).save(any());
        verify(notificador, times(1)).despuesDelCommit(any(), any());
        verify(pagoADevolverRepository, never()).save(any());
    }

    @Test
    void siFallaLaConsultaElErrorSaleYNoSeRegistraNada() {
        when(mercadoPagoService.consultarPago("555")).thenThrow(new MercadoPagoException("404", null));

        assertThrows(MercadoPagoException.class, () -> pagoService.procesarNotificacionPago("555"));

        verifyNoInteractions(pagoRepository, pagoADevolverRepository, ticketRepository, notificador, auditoria);
    }

    // ---- Pago que coincide ----

    @Test
    void unPagoQueCoincideConfirmaElPedidoYGuardaElId() {
        PagoPedidoLugarEntity pago = pagoPedido(EestadoPago.PENDIENTE);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(t -> t.getArgument(0));

        pagoService.procesarPagoConsultado(aprobado("555", pago.getPublicId(), TOTAL));

        verify(entityManager).refresh(pago.getPedido(), LockModeType.PESSIMISTIC_WRITE);
        assertEquals(EestadoPago.PAGADO, pago.getEestadoPago());
        assertEquals("555", pago.getPaymentIdMp());
        assertEquals(EEstadoPedido.CONFIRMADO, pago.getPedido().getEstadoPedido());
        verify(mercadoPagoService).invalidarPreferenciaPago(eq("pref-pedido"), any());
        verify(notificador).despuesDelCommit(eq("pago de pedido confirmado"), any());
        verify(pagoADevolverRepository, never()).save(any());
    }

    @Test
    void unaDiferenciaDeMenosDeUnCentavoSeAcepta() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.PENDIENTE, EestadoPago.PENDIENTE);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(t -> t.getArgument(0));

        pagoService.procesarPagoConsultado(new PagoMP("555", "approved", pago.getPublicId().toString(),
                new BigDecimal("15000.004"), "ARS"));

        assertEquals(EReservaEstado.CONFIRMADA, pago.getReserva().getEstadoReserva());
        verify(pagoADevolverRepository, never()).save(any());
    }

    // ---- Segundo pago ----

    @Test
    void unSegundoPagoDistintoDeUnaReservaQuedaADevolverSinCambiarElEstado() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.CONFIRMADA, EestadoPago.PAGADO);
        pago.setPaymentIdMp("111");
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("222", pago.getPublicId(), TOTAL));

        PagoADevolverEntity devolucion = devolucionGuardada();
        assertEquals(EMotivoDevolucion.SEGUNDO_PAGO, devolucion.getMotivo());
        assertEquals("222", devolucion.getPaymentIdMp());
        assertSame(pago, devolucion.getPago());
        assertEquals(0, new BigDecimal("15000.0").compareTo(devolucion.getMonto()));
        assertEquals("ARS", devolucion.getMoneda());
        // C.6: entra pendiente y marcado como pago de Mercado Pago (se devuelve desde el panel)
        assertEquals(EEstadoDevolucion.PENDIENTE, devolucion.getEstado());
        assertEquals(MetodoPago.MERCADO_PAGO, devolucion.getMetodoPago());
        // Nada cambia: el pago conserva el primer id y la reserva su estado
        assertEquals("111", pago.getPaymentIdMp());
        assertEquals(EReservaEstado.CONFIRMADA, pago.getReserva().getEstadoReserva());
        verify(pagoRepository, never()).save(any());
        verify(reservaRepository, never()).save(any());
        verify(ticketRepository, never()).save(any());
        verify(auditoria).marcarParaRevisar(eq(pago.getReserva()), contains("devolver"));
        verifyNoInteractions(notificador);
    }

    @Test
    void unPagoOnlineDeUnaReservaCobradaEnElMostradorQuedaADevolver() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.CONFIRMADA, EestadoPago.PAGADO);
        pago.setMetodoPago(MetodoPago.EFECTIVO);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("222", pago.getPublicId(), TOTAL));

        assertEquals(EMotivoDevolucion.SEGUNDO_PAGO, devolucionGuardada().getMotivo());
        assertNull(pago.getPaymentIdMp());
        assertEquals(MetodoPago.EFECTIVO, pago.getMetodoPago());
        verify(ticketRepository, never()).save(any());
        verifyNoInteractions(notificador);
    }

    @Test
    void unSegundoPagoDistintoDeUnPedidoQuedaADevolverSinCambiarElEstado() {
        PagoPedidoLugarEntity pago = pagoPedido(EestadoPago.PAGADO);
        pago.setPaymentIdMp("111");
        pago.getPedido().setEstadoPedido(EEstadoPedido.PREPARANDO);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("222", pago.getPublicId(), TOTAL));

        PagoADevolverEntity devolucion = devolucionGuardada();
        assertEquals(EMotivoDevolucion.SEGUNDO_PAGO, devolucion.getMotivo());
        assertSame(pago, devolucion.getPago());
        assertEquals("111", pago.getPaymentIdMp());
        assertEquals(EEstadoPedido.PREPARANDO, pago.getPedido().getEstadoPedido());
        verify(pagoRepository, never()).save(any());
        verifyNoInteractions(ticketRepository, pedidoRepository, notificador);
    }

    // ---- Monto y moneda ----

    @Test
    void unMontoDistintoEnUnaReservaQuedaADevolverYLaReservaSiguePendiente() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.PENDIENTE, EestadoPago.PENDIENTE);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("555", pago.getPublicId(), 100.0));

        PagoADevolverEntity devolucion = devolucionGuardada();
        assertEquals(EMotivoDevolucion.MONTO_NO_COINCIDE, devolucion.getMotivo());
        assertEquals(EReservaEstado.PENDIENTE, pago.getReserva().getEstadoReserva());
        assertEquals(EestadoPago.PENDIENTE, pago.getEestadoPago());
        assertNull(pago.getPaymentIdMp());
        verify(ticketRepository, never()).save(any());
        verify(mercadoPagoService, never()).invalidarPreferenciaPago(any(), any());
        verify(auditoria).marcarParaRevisar(eq(pago.getReserva()), contains("no coincide"));
        verifyNoInteractions(notificador);
    }

    @Test
    void unMontoDistintoEnUnPedidoQuedaADevolverYElPedidoSiguePendiente() {
        PagoPedidoLugarEntity pago = pagoPedido(EestadoPago.PENDIENTE);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("555", pago.getPublicId(), TOTAL + 1));

        assertEquals(EMotivoDevolucion.MONTO_NO_COINCIDE, devolucionGuardada().getMotivo());
        assertEquals(EEstadoPedido.PENDIENTE_PAGO, pago.getPedido().getEstadoPedido());
        assertEquals(EestadoPago.PENDIENTE, pago.getEestadoPago());
        verify(pagoRepository, never()).save(any());
        verifyNoInteractions(ticketRepository, pedidoRepository, notificador);
    }

    @Test
    void unaMonedaDistintaQuedaADevolver() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.PENDIENTE, EestadoPago.PENDIENTE);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(new PagoMP("555", "approved", pago.getPublicId().toString(),
                BigDecimal.valueOf(TOTAL), "USD"));

        assertEquals(EMotivoDevolucion.MONTO_NO_COINCIDE, devolucionGuardada().getMotivo());
        assertEquals(EReservaEstado.PENDIENTE, pago.getReserva().getEstadoReserva());
        verifyNoInteractions(ticketRepository, notificador);
    }

    @Test
    void unPagoSinMontoInformadoQuedaADevolver() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.PENDIENTE, EestadoPago.PENDIENTE);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(new PagoMP("555", "approved", pago.getPublicId().toString(), null, "ARS"));

        assertEquals(EMotivoDevolucion.MONTO_NO_COINCIDE, devolucionGuardada().getMotivo());
        verifyNoInteractions(ticketRepository, notificador);
    }

    // ---- Referencia externa ----

    @Test
    void unaReferenciaQueNoEsUnUuidQuedaADevolverSinPago() {
        pagoService.procesarPagoConsultado(new PagoMP("555", "approved", "no-es-un-uuid",
                BigDecimal.valueOf(TOTAL), "ARS"));

        PagoADevolverEntity devolucion = devolucionGuardada();
        assertEquals(EMotivoDevolucion.REFERENCIA_NO_COINCIDE, devolucion.getMotivo());
        assertNull(devolucion.getPago());
        verify(pagoRepository, never()).findByPublicId(any());
        verifyNoInteractions(ticketRepository, notificador, auditoria, entityManager);
    }

    @Test
    void unaReferenciaVaciaQuedaADevolverSinPago() {
        pagoService.procesarPagoConsultado(new PagoMP("555", "approved", null, BigDecimal.valueOf(TOTAL), "ARS"));

        assertEquals(EMotivoDevolucion.REFERENCIA_NO_COINCIDE, devolucionGuardada().getMotivo());
        verifyNoInteractions(ticketRepository, notificador, auditoria, entityManager);
    }

    @Test
    void unaReferenciaInexistenteQuedaADevolverSinPago() {
        UUID referencia = UUID.randomUUID();
        when(pagoRepository.findByPublicId(referencia)).thenReturn(Optional.empty());

        pagoService.procesarPagoConsultado(aprobado("555", referencia, TOTAL));

        PagoADevolverEntity devolucion = devolucionGuardada();
        assertEquals(EMotivoDevolucion.REFERENCIA_NO_COINCIDE, devolucion.getMotivo());
        assertNull(devolucion.getPago());
        verifyNoInteractions(ticketRepository, notificador, auditoria, entityManager);
    }

    @Test
    void unaReferenciaDeUnPagoPresencialSinPreferenciaQuedaADevolverSinTocarlo() {
        PagoReservaEntity pago = pagoReserva(EReservaEstado.CONFIRMADA, EestadoPago.PENDIENTE);
        pago.setPreferenceIdMp(null);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("555", pago.getPublicId(), TOTAL));

        assertEquals(EMotivoDevolucion.REFERENCIA_NO_COINCIDE, devolucionGuardada().getMotivo());
        assertEquals(EestadoPago.PENDIENTE, pago.getEestadoPago());
        assertNull(pago.getPaymentIdMp());
        verify(pagoRepository, never()).save(any());
        verifyNoInteractions(ticketRepository, notificador, auditoria, entityManager);
    }

    // ---- Pago tardío de un pedido (C.5) ----

    @Test
    void unPagoTardioDeUnPedidoCanceladoNoLoReviveYQuedaADevolver() {
        // El scheduler canceló el pedido a los 10 minutos y después llegó el pago aprobado
        PagoPedidoLugarEntity pago = pagoPedido(EestadoPago.RECHAZADO);
        pago.getPedido().setEstadoPedido(EEstadoPedido.CANCELADO);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(empleadosRepositorio.findByRol_TipoRolAndEstadoEmpleado(EtipoRol.GERENTE, EEstadoEmpleado.ACTIVO))
                .thenReturn(List.of(EmpleadoEntity.builder().email("gerente@ejemplo.test").build()));

        pagoService.procesarPagoConsultado(aprobado("555", pago.getPublicId(), TOTAL));

        verify(entityManager).refresh(pago.getPedido(), LockModeType.PESSIMISTIC_WRITE);
        PagoADevolverEntity devolucion = devolucionGuardada();
        assertEquals(EMotivoDevolucion.PAGO_TARDIO, devolucion.getMotivo());
        assertEquals("555", devolucion.getPaymentIdMp());
        assertSame(pago, devolucion.getPago());
        // Nada se reactiva: pedido cancelado, pago rechazado, sin ticket ni mail al cliente
        assertEquals(EEstadoPedido.CANCELADO, pago.getPedido().getEstadoPedido());
        assertEquals(EestadoPago.RECHAZADO, pago.getEestadoPago());
        assertNull(pago.getPaymentIdMp());
        verify(pagoRepository, never()).save(any());
        verifyNoInteractions(ticketRepository, pedidoRepository, mercadoPagoService);
        verify(notificador, never()).despuesDelCommit(eq("pago de pedido confirmado"), any());

        ArgumentCaptor<Runnable> aviso = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador).despuesDelCommit(eq("pago tardío a devolver"), aviso.capture());
        aviso.getValue().run();
        ArgumentCaptor<DatosPagoADevolverEmail> datos = ArgumentCaptor.forClass(DatosPagoADevolverEmail.class);
        verify(emailService).pagoTardioADevolver(datos.capture(), eq(List.of("gerente@ejemplo.test")));
        assertEquals("Pedido", datos.getValue().operacion());
        assertEquals(pago.getPedido().getPublicId(), datos.getValue().codigo());
        assertEquals("CANCELADO", datos.getValue().estado());
    }

    @Test
    void unPagoTardioDeUnPedidoConMontoDistintoQuedaComoPagoTardio() {
        PagoPedidoLugarEntity pago = pagoPedido(EestadoPago.RECHAZADO);
        pago.getPedido().setEstadoPedido(EEstadoPedido.CANCELADO);
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));

        pagoService.procesarPagoConsultado(aprobado("555", pago.getPublicId(), TOTAL + 1));

        assertEquals(EMotivoDevolucion.PAGO_TARDIO, devolucionGuardada().getMotivo());
        assertEquals(EEstadoPedido.CANCELADO, pago.getPedido().getEstadoPedido());
        verifyNoInteractions(ticketRepository, pedidoRepository);
    }

    // ---- Auxiliares ----

    private static PagoMP aprobado(String id, UUID referencia, double monto) {
        return new PagoMP(id, "approved", referencia.toString(), BigDecimal.valueOf(monto), "ARS");
    }

    private PagoADevolverEntity devolucionGuardada() {
        ArgumentCaptor<PagoADevolverEntity> captor = ArgumentCaptor.forClass(PagoADevolverEntity.class);
        verify(pagoADevolverRepository).save(captor.capture());
        PagoADevolverEntity devolucion = captor.getValue();
        assertNotNull(devolucion.getFechaRegistro());
        assertTrue(devolucion.getDetalle().contains("devolver"));
        return devolucion;
    }

    private static ClienteEntity cliente() {
        return ClienteEntity.builder().nombre("Cliente").email("cliente@ejemplo.test").build();
    }

    private static PagoReservaEntity pagoReserva(EReservaEstado estadoReserva, EestadoPago estadoPago) {
        ReservaEntity reserva = ReservaEntity.builder()
                .publicId(UUID.randomUUID())
                .estadoReserva(estadoReserva)
                .montoTotal(TOTAL)
                .fechaInicio(LocalDate.now())
                .fechaFin(LocalDate.now())
                .fechaCreacion(LocalDateTime.now().minusMinutes(5))
                .cliente(cliente())
                .recursos(new ArrayList<>())
                .build();
        PagoReservaEntity pago = PagoReservaEntity.builder()
                .publicId(UUID.randomUUID())
                .monto(TOTAL)
                .eestadoPago(estadoPago)
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .preferenceIdMp("pref-reserva")
                .reserva(reserva)
                .build();
        reserva.setPagosReservaaa(pago);
        return pago;
    }

    private static PagoPedidoLugarEntity pagoPedido(EestadoPago estadoPago) {
        PedidoLugarEntity pedido = PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .tipoPedido(ETipoPedido.CARPA)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .fechaPedido(LocalDate.now())
                .fechaCreacion(LocalDateTime.now().minusMinutes(3))
                .cliente(cliente())
                .detallePedidos(new ArrayList<>())
                .build();
        return PagoPedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .monto(TOTAL)
                .eestadoPago(estadoPago)
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .preferenceIdMp("pref-pedido")
                .pedido(pedido)
                .build();
    }
}
