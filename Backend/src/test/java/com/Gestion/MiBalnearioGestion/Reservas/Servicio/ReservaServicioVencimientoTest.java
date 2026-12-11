package com.Gestion.MiBalnearioGestion.Reservas.Servicio;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.CarpaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.CocheraEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.TemporadaValidator;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.RecursoRepositorio;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EAccionReserva;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Exception.ReservaException;
import com.Gestion.MiBalnearioGestion.Reservas.Mapper.ReservaMapper;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
 * Vencimiento de reservas pendientes y límite de anticipación para pagar en el balneario (ADR 0007).
 * Sin base de datos: repositorios, Mercado Pago, auditoría y mails son falsos.
 */
@ExtendWith(MockitoExtension.class)
class ReservaServicioVencimientoTest {

    @Mock private ReservaRepository reservaRepository;
    @Mock private ClientesRepository clienteRepository;
    @Mock private RecursoRepositorio recursoRepositorio;
    @Mock private IPagoRepository ipagoRepository;
    @Mock private ReservaMapper reservaMapper;
    @Mock private MercadoPagoService mercadoPagoService;
    @Mock private TemporadaValidator temporadaValidator;
    @Mock private EmailService emailService;
    @Mock private ReservaAuditoriaServicio auditoria;
    @Mock private Notificador notificador;
    @Mock private EntityManager entityManager;

    @Mock private SolicitudClienteRepository solicitudRepository;

    @InjectMocks private ReservaServicio reservaServicio;

    // ---- Vencimiento ----

    @Test
    void unaReservaDelBalnearioQueNoSePresentoQuedaVencida() {
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE, null);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.VENCIDA, reserva.getEstadoReserva());
        verify(reservaRepository).save(reserva);
        verify(auditoria).registrar(eq(reserva), eq(EAccionReserva.VENCIDA), isNull(), anyString());
        verifyNoInteractions(mercadoPagoService);
    }

    @Test
    void unaReservaOnlineSinPagarQuedaCanceladaYSeInvalidaElLink() {
        UUID id = UUID.randomUUID();
        PagoReservaEntity pago = PagoReservaEntity.builder()
                .eestadoPago(EestadoPago.PENDIENTE).metodoPago(MetodoPago.MERCADO_PAGO).preferenceIdMp("pref-1").build();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE, pago);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.CANCELADA, reserva.getEstadoReserva());
        assertEquals(EestadoPago.RECHAZADO, pago.getEestadoPago());
        verify(mercadoPagoService).invalidarPreferenciaPago(eq("pref-1"), any());
    }

    @Test
    void noVenceUnaReservaQueSeCobroMientrasCorriaElScheduler() {
        // El scheduler la leyó pendiente, pero al releerla bloqueada ya estaba confirmada por el cobro
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.CONFIRMADA, null);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(auditoria, notificador, mercadoPagoService);
    }

    @Test
    void noVenceUnaReservaPendienteConElPagoYaAprobado() {
        UUID id = UUID.randomUUID();
        PagoReservaEntity pago = PagoReservaEntity.builder()
                .eestadoPago(EestadoPago.PAGADO).preferenceIdMp("pref-1").build();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE, pago);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.PENDIENTE, reserva.getEstadoReserva());
        assertEquals(EestadoPago.PAGADO, pago.getEestadoPago());
        verify(reservaRepository, never()).save(any());
    }

    // ---- Anticipación para pagar en el balneario ----

    @Test
    void seAceptaPagarEnElBalnearioHastaDosDiasAntes() {
        assertDoesNotThrow(() -> reservaServicio.validarAnticipacionPagoEnBalneario(LocalDate.now()));
        assertDoesNotThrow(() -> reservaServicio.validarAnticipacionPagoEnBalneario(LocalDate.now().plusDays(2)));
    }

    @Test
    void conMasDeDosDiasDeAnticipacionHayQuePagarOnline() {
        assertThrows(ReservaException.class,
                () -> reservaServicio.validarAnticipacionPagoEnBalneario(LocalDate.now().plusDays(3)));
    }

    @Test
    void reservarSinPagoConMasDeDosDiasNoCreaNada() {
        ReservaDTO dto = ReservaDTO.builder()
                .clientePublicId(UUID.randomUUID())
                .fechaInicio(LocalDate.now().plusDays(10))
                .fechaFin(LocalDate.now().plusDays(10))
                .modalidad(EModalidad.DIA)
                .recursosPublicIds(List.of(UUID.randomUUID()))
                .build();

        assertThrows(ReservaException.class, () -> reservaServicio.reservarSinPago(dto));
        verifyNoInteractions(recursoRepositorio, reservaRepository, notificador);
    }

    // ---- Cocheras que quedan sin carpa ni sombrilla al vencer ----

    @Test
    void alVencerUnaCarpaSeCancelaSuCocheraSinCobrar() {
        UUID id = UUID.randomUUID();
        ReservaEntity carpa = conRecurso(reserva(id, EReservaEstado.PENDIENTE, null), CarpaEntity.builder().build());
        ReservaEntity cochera = conRecurso(reserva(UUID.randomUUID(), EReservaEstado.CONFIRMADA, null), CocheraEntity.builder().build());
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(carpa));
        when(reservaRepository.cocherasDelClienteEnRango(any(), any(), any(), any(), eq(id))).thenReturn(List.of(cochera));
        when(reservaRepository.clienteTieneAlojamientoQueCubreExcluyendo(any(), any(), any(), any(), eq(id))).thenReturn(false);

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.VENCIDA, carpa.getEstadoReserva());
        assertEquals(EReservaEstado.CANCELADA, cochera.getEstadoReserva());
        verify(auditoria).registrar(eq(cochera), eq(EAccionReserva.CANCELADA), isNull(), anyString());
        verify(notificador).despuesDelCommit(eq("cochera cancelada por vencimiento"), any());
    }

    @Test
    void alVencerUnaCarpaNoSeTocaUnaCocheraCobradaPeroQuedaParaRevisar() {
        UUID id = UUID.randomUUID();
        ReservaEntity carpa = conRecurso(reserva(id, EReservaEstado.PENDIENTE, null), CarpaEntity.builder().build());
        PagoReservaEntity pagoCochera = PagoReservaEntity.builder().eestadoPago(EestadoPago.PAGADO).build();
        ReservaEntity cochera = conRecurso(reserva(UUID.randomUUID(), EReservaEstado.CONFIRMADA, pagoCochera), CocheraEntity.builder().build());
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(carpa));
        when(reservaRepository.cocherasDelClienteEnRango(any(), any(), any(), any(), eq(id))).thenReturn(List.of(cochera));
        when(reservaRepository.clienteTieneAlojamientoQueCubreExcluyendo(any(), any(), any(), any(), eq(id))).thenReturn(false);

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.CONFIRMADA, cochera.getEstadoReserva());
        assertEquals(EestadoPago.PAGADO, pagoCochera.getEestadoPago());
        verify(auditoria).marcarParaRevisar(eq(cochera), contains("revisarla"));
    }

    @Test
    void alVencerSeBloqueanYRelenLasCocherasEnOrdenDeId() {
        UUID id = UUID.randomUUID();
        ReservaEntity carpa = conRecurso(reserva(id, EReservaEstado.PENDIENTE, null), CarpaEntity.builder().build());
        PagoReservaEntity pagoCochera1 = PagoReservaEntity.builder().eestadoPago(EestadoPago.PENDIENTE).build();
        ReservaEntity cochera2 = conRecurso(reserva(UUID.randomUUID(), EReservaEstado.CONFIRMADA, null), CocheraEntity.builder().build());
        ReservaEntity cochera1 = conRecurso(reserva(UUID.randomUUID(), EReservaEstado.CONFIRMADA, pagoCochera1), CocheraEntity.builder().build());
        cochera2.setId(2L);
        cochera1.setId(1L);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(carpa));
        // La consulta las devuelve desordenadas
        when(reservaRepository.cocherasDelClienteEnRango(any(), any(), any(), any(), eq(id))).thenReturn(List.of(cochera2, cochera1));
        when(reservaRepository.clienteTieneAlojamientoQueCubreExcluyendo(any(), any(), any(), any(), eq(id))).thenReturn(false);

        reservaServicio.cancelarReservaPorExpiracion(id);

        InOrder orden = inOrder(entityManager);
        orden.verify(entityManager).refresh(cochera1, LockModeType.PESSIMISTIC_WRITE);
        orden.verify(entityManager).refresh(pagoCochera1, LockModeType.PESSIMISTIC_WRITE);
        orden.verify(entityManager).refresh(cochera2, LockModeType.PESSIMISTIC_WRITE);
        assertEquals(EReservaEstado.CANCELADA, cochera1.getEstadoReserva());
        assertEquals(EReservaEstado.CANCELADA, cochera2.getEstadoReserva());
    }

    @Test
    void unaCocheraCobradaEnElMostradorMientrasVenceLaCarpaNoSeCancela() {
        UUID id = UUID.randomUUID();
        ReservaEntity carpa = conRecurso(reserva(id, EReservaEstado.PENDIENTE, null), CarpaEntity.builder().build());
        PagoReservaEntity pagoCochera = PagoReservaEntity.builder().eestadoPago(EestadoPago.PENDIENTE).build();
        ReservaEntity cochera = conRecurso(reserva(UUID.randomUUID(), EReservaEstado.PENDIENTE, pagoCochera), CocheraEntity.builder().build());
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(carpa));
        when(reservaRepository.cocherasDelClienteEnRango(any(), any(), any(), any(), eq(id))).thenReturn(List.of(cochera));
        when(reservaRepository.clienteTieneAlojamientoQueCubreExcluyendo(any(), any(), any(), any(), eq(id))).thenReturn(false);
        // Al releer con bloqueo aparece el cobro que el mostrador terminó mientras tanto
        doAnswer(inv -> {
            cochera.setEstadoReserva(EReservaEstado.CONFIRMADA);
            return null;
        }).when(entityManager).refresh(cochera, LockModeType.PESSIMISTIC_WRITE);
        doAnswer(inv -> {
            pagoCochera.setEestadoPago(EestadoPago.PAGADO);
            return null;
        }).when(entityManager).refresh(pagoCochera, LockModeType.PESSIMISTIC_WRITE);

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.CONFIRMADA, cochera.getEstadoReserva());
        assertEquals(EestadoPago.PAGADO, pagoCochera.getEestadoPago());
        verify(auditoria).marcarParaRevisar(eq(cochera), contains("revisarla"));
        verify(auditoria, never()).registrar(eq(cochera), any(), any(), any());
        verify(notificador, never()).despuesDelCommit(eq("cochera cancelada por vencimiento"), any());
    }

    @Test
    void unaCocheraSinPagoQueSeCobroMientrasVenceLaCarpaNoSeCancela() {
        // El pago no existía al leer la cochera: lo creó el cobro que tenía el bloqueo
        UUID id = UUID.randomUUID();
        ReservaEntity carpa = conRecurso(reserva(id, EReservaEstado.PENDIENTE, null), CarpaEntity.builder().build());
        ReservaEntity cochera = conRecurso(reserva(UUID.randomUUID(), EReservaEstado.CONFIRMADA, null), CocheraEntity.builder().build());
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(carpa));
        when(reservaRepository.cocherasDelClienteEnRango(any(), any(), any(), any(), eq(id))).thenReturn(List.of(cochera));
        when(reservaRepository.clienteTieneAlojamientoQueCubreExcluyendo(any(), any(), any(), any(), eq(id))).thenReturn(false);
        when(ipagoRepository.findByReservaPublicId(cochera.getPublicId()))
                .thenReturn(Optional.of(PagoReservaEntity.builder().eestadoPago(EestadoPago.PAGADO).build()));

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.VENCIDA, carpa.getEstadoReserva());
        assertEquals(EReservaEstado.CONFIRMADA, cochera.getEstadoReserva());
        verify(auditoria).marcarParaRevisar(eq(cochera), contains("revisarla"));
    }

    @Test
    void unaCocheraQueYaNoEstaActivaAlReleerlaNoSeToca() {
        UUID id = UUID.randomUUID();
        ReservaEntity carpa = conRecurso(reserva(id, EReservaEstado.PENDIENTE, null), CarpaEntity.builder().build());
        ReservaEntity cochera = conRecurso(reserva(UUID.randomUUID(), EReservaEstado.CONFIRMADA, null), CocheraEntity.builder().build());
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(carpa));
        when(reservaRepository.cocherasDelClienteEnRango(any(), any(), any(), any(), eq(id))).thenReturn(List.of(cochera));
        when(reservaRepository.clienteTieneAlojamientoQueCubreExcluyendo(any(), any(), any(), any(), eq(id))).thenReturn(false);
        doAnswer(inv -> {
            cochera.setEstadoReserva(EReservaEstado.CANCELADA);
            return null;
        }).when(entityManager).refresh(cochera, LockModeType.PESSIMISTIC_WRITE);

        reservaServicio.cancelarReservaPorExpiracion(id);

        assertEquals(EReservaEstado.CANCELADA, cochera.getEstadoReserva());
        verify(auditoria, never()).registrar(eq(cochera), any(), any(), any());
        verify(auditoria, never()).marcarParaRevisar(eq(cochera), any());
        verify(notificador, never()).despuesDelCommit(eq("cochera cancelada por vencimiento"), any());
    }

    // ---- Link de Mercado Pago al cancelar o rechazar ----

    @Test
    void rechazarUnaReservaOnlineInvalidaElLink() {
        UUID id = UUID.randomUUID();
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PENDIENTE).preferenceIdMp("pref-2").build();
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva(id, EReservaEstado.PENDIENTE, pago)));
        when(reservaRepository.save(any())).thenAnswer(guardada -> guardada.getArgument(0));
        when(reservaMapper.convertToDTO(any())).thenReturn(new ReservaDTO());

        reservaServicio.rechazarReserva(id);

        // Se lee con bloqueo: espera al webhook y al cobro en el mostrador
        verify(reservaRepository).bloquearPorPublicId(id);
        verify(reservaRepository, never()).findByPublicId(any());
        verify(mercadoPagoService).invalidarPreferenciaPago(eq("pref-2"), any());
    }

    @Test
    void rechazarUnaReservaQueSePagoMientrasSeEsperabaElBloqueoNoLaToca() {
        // Al conseguir el bloqueo, el webhook ya la había confirmado con el pago aprobado
        UUID id = UUID.randomUUID();
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PAGADO).preferenceIdMp("pref-4").build();
        ReservaEntity reserva = reserva(id, EReservaEstado.CONFIRMADA, pago);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));

        assertThrows(ReservaException.class, () -> reservaServicio.rechazarReserva(id));

        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        verifyNoInteractions(mercadoPagoService, notificador);
        verify(reservaRepository, never()).save(any());
    }

    @Test
    void rechazarUnaReservaOnlineSeHaceAunqueMercadoPagoFalle() {
        UUID id = UUID.randomUUID();
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PENDIENTE).preferenceIdMp("pref-5").build();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE, pago);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));
        when(reservaRepository.save(any())).thenAnswer(guardada -> guardada.getArgument(0));
        when(reservaMapper.convertToDTO(any())).thenReturn(new ReservaDTO());
        doThrow(new RuntimeException("Mercado Pago no responde")).when(mercadoPagoService).invalidarPreferenciaPago(any(), any());

        reservaServicio.rechazarReserva(id);

        assertEquals(EReservaEstado.RECHAZADA, reserva.getEstadoReserva());
        verify(notificador).despuesDelCommit(eq("solicitud rechazada"), any());
    }

    @Test
    void rechazarUnaReservaSinLinkNoLlamaAMercadoPago() {
        // Reserva para pagar en el balneario: no tiene preferencia
        UUID id = UUID.randomUUID();
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PENDIENTE).build();
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva(id, EReservaEstado.PENDIENTE, pago)));
        when(reservaRepository.save(any())).thenAnswer(guardada -> guardada.getArgument(0));
        when(reservaMapper.convertToDTO(any())).thenReturn(new ReservaDTO());

        reservaServicio.rechazarReserva(id);

        verifyNoInteractions(mercadoPagoService);
    }

    @Test
    void confirmarUnaReservaTambienLaLeeConBloqueo() {
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE, PagoReservaEntity.builder().eestadoPago(EestadoPago.PENDIENTE).build());
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));
        when(reservaRepository.save(any())).thenAnswer(guardada -> guardada.getArgument(0));
        when(reservaMapper.convertToDTO(any())).thenReturn(new ReservaDTO());

        reservaServicio.confirmarReserva(id);

        verify(reservaRepository, never()).findByPublicId(any());
        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
    }

    @Test
    void cancelarPorElPersonalInvalidaElLinkAunqueMercadoPagoFalle() {
        UUID id = UUID.randomUUID();
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PENDIENTE).preferenceIdMp("pref-3").build();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE, pago);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));
        doThrow(new RuntimeException("Mercado Pago no responde")).when(mercadoPagoService).invalidarPreferenciaPago(any(), any());

        reservaServicio.cancelarReservaPorPersonal(id, false);

        verify(mercadoPagoService).invalidarPreferenciaPago(eq("pref-3"), any());
        assertEquals(EReservaEstado.CANCELADA, reserva.getEstadoReserva());
    }

    // ---- Resolver un aviso "Requiere revisión" ----

    @Test
    void resolverUnAvisoQuitaLaMarcaYRegistraElMotivo() {
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.CONFIRMADA, null);
        reserva.setRequiereRevision(true);
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));
        when(reservaMapper.convertToDTO(any())).thenReturn(new ReservaDTO());

        ReservaDTO dto = reservaServicio.resolverRevision(id, "  Se devolvió el pago desde Mercado Pago ");

        assertFalse(reserva.isRequiereRevision());
        assertEquals(Boolean.FALSE, dto.getRequiereRevision());
        verify(reservaRepository).save(reserva);
        verify(auditoria).registrar(reserva, EAccionReserva.REVISION_RESUELTA, "Se devolvió el pago desde Mercado Pago", null);
    }

    @Test
    void noSePuedeResolverUnaReservaSinAvisos() {
        UUID id = UUID.randomUUID();
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva(id, EReservaEstado.CONFIRMADA, null)));

        assertThrows(DatosInvalidoException.class, () -> reservaServicio.resolverRevision(id, "Motivo válido"));
        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(auditoria);
    }

    private ReservaEntity conRecurso(ReservaEntity reserva, RecursoEntity recurso) {
        reserva.getRecursos().add(recurso);
        reserva.getCliente().setPublicId(UUID.randomUUID());
        return reserva;
    }

    private ReservaEntity reserva(UUID id, EReservaEstado estado, PagoReservaEntity pago) {
        ReservaEntity reserva = ReservaEntity.builder()
                .publicId(id)
                .estadoReserva(estado)
                .montoTotal(10000.0)
                .fechaInicio(LocalDate.now().minusDays(1))
                .fechaFin(LocalDate.now().minusDays(1))
                .fechaCreacion(LocalDateTime.now().minusDays(1))
                .cliente(ClienteEntity.builder().nombre("Cliente").email("cliente@ejemplo.test").build())
                .recursos(new ArrayList<>())
                .pagosReservaaa(pago)
                .build();
        if (pago != null) pago.setReserva(reserva);
        return reserva;
    }
}
