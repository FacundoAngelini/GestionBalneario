package com.Gestion.MiBalnearioGestion.Reservas.Servicio;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.CarpaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.PrecioRecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.TemporadaValidator;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import com.Gestion.MiBalnearioGestion.Recursos.Exception.RecursoOcupadoException;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.RecursoRepositorio;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.CancelarReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.CheckoutResponseDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EAccionReserva;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Exception.ReservaException;
import com.Gestion.MiBalnearioGestion.Reservas.Mapper.ReservaMapper;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
 * Transiciones de estado de una reserva que no cubren los otros tests: creación (online y en el balneario),
 * cancelación por el cliente y por el personal. El vencimiento está en ReservaServicioVencimientoTest.
 * Sin base de datos: repositorios, Mercado Pago, auditoría y mails son falsos.
 */
@ExtendWith(MockitoExtension.class)
class ReservaServicioTransicionesTest {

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

    @InjectMocks private ReservaServicio reservaServicio;

    private final UUID clienteId = UUID.randomUUID();
    private final UUID recursoId = UUID.randomUUID();

    // ---- Creación ----

    @Test
    void conPagoOnlineQuedaPendienteConUnPagoPendienteYUnLinkDe15Minutos() {
        ReservaDTO dto = dto(LocalDate.now().plusDays(5), LocalDate.now().plusDays(6));
        prepararCreacion(true);
        when(ipagoRepository.save(any(PagoReservaEntity.class))).thenAnswer(inv -> {
            PagoReservaEntity pago = inv.getArgument(0);
            if (pago.getPublicId() == null) pago.setPublicId(UUID.randomUUID());
            return pago;
        });
        when(mercadoPagoService.crearPreferenciaPago(any(), anyDouble(), anyString(), anyInt(), any(), any()))
                .thenReturn(new MercadoPagoService.PreferenciaMP("pref-1", "https://mp.test/checkout"));

        CheckoutResponseDTO respuesta = reservaServicio.crearReservaYGenerarCheckout(dto);

        ReservaEntity reserva = reservaGuardada();
        assertEquals(EReservaEstado.PENDIENTE, reserva.getEstadoReserva());
        assertFalse(reserva.isReservado());
        assertEquals(2000.0, reserva.getMontoTotal(), 0.001); // 2 días a $1000
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        assertEquals(EestadoPago.PENDIENTE, pago.getEestadoPago());
        assertEquals(MetodoPago.MERCADO_PAGO, pago.getMetodoPago());
        assertEquals("pref-1", pago.getPreferenceIdMp());
        assertEquals("https://mp.test/checkout", respuesta.getUrlMercadoPago());
        // Plazo de pago online: el mismo de la preferencia, el scheduler y el mail (ADR 0001)
        verify(mercadoPagoService).crearPreferenciaPago(eq(pago.getPublicId()), eq(2000.0), anyString(),
                eq(15), eq(MercadoPagoService.OperacionPago.RESERVA), eq(reserva.getPublicId()));
        assertEquals(15, ReservaServicio.MINUTOS_PAGO_ONLINE);
        verify(auditoria).registrar(eq(reserva), eq(EAccionReserva.CREADA), isNull(), anyString());
        verify(notificador).despuesDelCommit(eq("reserva pendiente de pago"), any());
    }

    @Test
    void paraPagarEnElBalnearioQuedaPendienteSinPagoNiLink() {
        // Sin pago: así el scheduler la vence al terminar el día de inicio, no a los 15 minutos
        ReservaDTO dto = dto(LocalDate.now().plusDays(1), LocalDate.now().plusDays(1));
        prepararCreacion(true);
        when(reservaMapper.convertToDTO(any())).thenReturn(new ReservaDTO());

        reservaServicio.reservarSinPago(dto);

        ReservaEntity reserva = reservaGuardada();
        assertEquals(EReservaEstado.PENDIENTE, reserva.getEstadoReserva());
        assertNull(reserva.getPagosReservaaa());
        verifyNoInteractions(ipagoRepository, mercadoPagoService);
        verify(auditoria).registrar(eq(reserva), eq(EAccionReserva.CREADA), isNull(), anyString());
        verify(notificador).despuesDelCommit(eq("solicitud de reserva recibida"), any());
    }

    @Test
    void conElRecursoOcupadoNoSeCreaNada() {
        ReservaDTO dto = dto(LocalDate.now().plusDays(5), LocalDate.now().plusDays(6));
        when(clienteRepository.findByPublicId(clienteId)).thenReturn(Optional.of(cliente(true)));
        when(reservaRepository.isRecursoOcupadoEnFechas(eq(recursoId), any(), any(), anyList())).thenReturn(true);

        assertThrows(RecursoOcupadoException.class, () -> reservaServicio.crearReservaYGenerarCheckout(dto));

        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(ipagoRepository, mercadoPagoService, auditoria, notificador);
    }

    @Test
    void unClienteDadoDeBajaNoPuedeReservar() {
        ReservaDTO dto = dto(LocalDate.now().plusDays(5), LocalDate.now().plusDays(6));
        when(clienteRepository.findByPublicId(clienteId)).thenReturn(Optional.of(cliente(false)));

        assertThrows(ReservaException.class, () -> reservaServicio.crearReservaYGenerarCheckout(dto));

        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(ipagoRepository, mercadoPagoService, auditoria, notificador);
    }

    @Test
    void noSeReservaUnaFechaPasada() {
        ReservaDTO dto = dto(LocalDate.now().minusDays(1), LocalDate.now());
        when(clienteRepository.findByPublicId(clienteId)).thenReturn(Optional.of(cliente(true)));

        assertThrows(ReservaException.class, () -> reservaServicio.crearReservaYGenerarCheckout(dto));

        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(ipagoRepository, mercadoPagoService, auditoria, notificador);
    }

    // ---- Cancelación por el cliente ----

    @Test
    void elClienteCancelaConAnticipacionYQuedaUnaSolaAuditoria() {
        PagoReservaEntity pago = PagoReservaEntity.builder()
                .eestadoPago(EestadoPago.PENDIENTE).metodoPago(MetodoPago.MERCADO_PAGO).preferenceIdMp("pref-1").build();
        ReservaEntity reserva = reserva(EReservaEstado.PENDIENTE, LocalDate.now().plusDays(5), pago);
        when(reservaRepository.findByPublicId(reserva.getPublicId())).thenReturn(Optional.of(reserva));

        reservaServicio.cancelarReservaConAnticipacion(cancelacion(reserva, clienteId));

        assertEquals(EReservaEstado.CANCELADA, reserva.getEstadoReserva());
        assertFalse(reserva.isReservado());
        assertEquals(EestadoPago.RECHAZADO, pago.getEestadoPago());
        // Una sola vez: antes se marcaba cancelada dos veces (auditoría y aviso a Mercado Pago duplicados)
        verify(auditoria, times(1)).registrar(eq(reserva), eq(EAccionReserva.CANCELADA), isNull(), eq("Cancelada por el cliente"));
        verify(mercadoPagoService, times(1)).invalidarPreferenciaPago(eq("pref-1"), any());
        verify(reservaRepository, times(1)).save(reserva);
        verify(notificador, times(1)).despuesDelCommit(eq("reserva cancelada por el cliente"), any());
    }

    @Test
    void elClienteNoPuedeCancelarConMenosDe48HorasDeAnticipacion() {
        ReservaEntity reserva = reserva(EReservaEstado.CONFIRMADA, LocalDate.now().plusDays(1), null);
        when(reservaRepository.findByPublicId(reserva.getPublicId())).thenReturn(Optional.of(reserva));

        assertThrows(DatosInvalidoException.class,
                () -> reservaServicio.cancelarReservaConAnticipacion(cancelacion(reserva, clienteId)));

        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(auditoria, notificador, mercadoPagoService);
    }

    @Test
    void unClienteNoPuedeCancelarLaReservaDeOtro() {
        ReservaEntity reserva = reserva(EReservaEstado.PENDIENTE, LocalDate.now().plusDays(5), null);
        when(reservaRepository.findByPublicId(reserva.getPublicId())).thenReturn(Optional.of(reserva));

        assertThrows(DatosInvalidoException.class,
                () -> reservaServicio.cancelarReservaConAnticipacion(cancelacion(reserva, UUID.randomUUID())));

        assertEquals(EReservaEstado.PENDIENTE, reserva.getEstadoReserva());
        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(auditoria, notificador);
    }

    @Test
    void elClienteNoPuedeCancelarUnaReservaPagada() {
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PAGADO).build();
        ReservaEntity reserva = reserva(EReservaEstado.CONFIRMADA, LocalDate.now().plusDays(5), pago);
        when(reservaRepository.findByPublicId(reserva.getPublicId())).thenReturn(Optional.of(reserva));

        assertThrows(DatosInvalidoException.class,
                () -> reservaServicio.cancelarReservaConAnticipacion(cancelacion(reserva, clienteId)));

        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        assertEquals(EestadoPago.PAGADO, pago.getEestadoPago());
        verifyNoInteractions(auditoria, notificador);
    }

    // ---- Cancelación por el personal ----

    @Test
    void elPersonalNoCancelaUnaReservaCobradaSinAnularAntesElCobro() {
        PagoReservaEntity pago = PagoReservaEntity.builder().eestadoPago(EestadoPago.PAGADO).build();
        ReservaEntity reserva = reserva(EReservaEstado.CONFIRMADA, LocalDate.now().plusDays(1), pago);
        when(reservaRepository.findByPublicId(reserva.getPublicId())).thenReturn(Optional.of(reserva));

        assertThrows(DatosInvalidoException.class,
                () -> reservaServicio.cancelarReservaPorPersonal(reserva.getPublicId(), false));

        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        assertEquals(EestadoPago.PAGADO, pago.getEestadoPago());
        verifyNoInteractions(auditoria, notificador);
    }

    @Test
    void elPersonalNoCancelaUnaReservaQueYaNoEstaActiva() {
        ReservaEntity reserva = reserva(EReservaEstado.FINALIZADA, LocalDate.now().minusDays(3), null);
        when(reservaRepository.findByPublicId(reserva.getPublicId())).thenReturn(Optional.of(reserva));

        assertThrows(DatosInvalidoException.class,
                () -> reservaServicio.cancelarReservaPorPersonal(reserva.getPublicId(), false));

        assertEquals(EReservaEstado.FINALIZADA, reserva.getEstadoReserva());
        verify(reservaRepository, never()).save(any());
        verifyNoInteractions(auditoria, notificador);
    }

    // ---- Ayudas ----

    /** Cliente activo, una carpa libre con tarifa por día de $1000 y los guardados devuelven la misma entidad. */
    private void prepararCreacion(boolean clienteActivo) {
        when(clienteRepository.findByPublicId(clienteId)).thenReturn(Optional.of(cliente(clienteActivo)));
        when(reservaRepository.isRecursoOcupadoEnFechas(eq(recursoId), any(), any(), anyList())).thenReturn(false);
        when(recursoRepositorio.findByPublicIdWithPrecios(recursoId)).thenReturn(Optional.of(carpa()));
        when(reservaRepository.save(any(ReservaEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private ReservaEntity reservaGuardada() {
        var captor = org.mockito.ArgumentCaptor.forClass(ReservaEntity.class);
        verify(reservaRepository, atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    private ReservaDTO dto(LocalDate inicio, LocalDate fin) {
        return ReservaDTO.builder()
                .clientePublicId(clienteId)
                .fechaInicio(inicio)
                .fechaFin(fin)
                .modalidad(EModalidad.DIA)
                .recursosPublicIds(List.of(recursoId))
                .build();
    }

    private ClienteEntity cliente(boolean activo) {
        return ClienteEntity.builder()
                .publicId(clienteId).nombre("Cliente").email("cliente@ejemplo.test").estado(activo).build();
    }

    private RecursoEntity carpa() {
        PrecioRecursoEntity precio = PrecioRecursoEntity.builder()
                .precio(1000.0)
                .modalidad(EModalidad.DIA)
                .fechaVigencia(LocalDate.now().minusDays(1))
                .fechaCaducada(LocalDate.now().plusDays(60))
                .build();
        return CarpaEntity.builder()
                .publicId(recursoId).nombre("Carpa 1").esReservable(true)
                .precioRecurso(new ArrayList<>(List.of(precio)))
                .build();
    }

    private ReservaEntity reserva(EReservaEstado estado, LocalDate inicio, PagoReservaEntity pago) {
        ReservaEntity reserva = ReservaEntity.builder()
                .publicId(UUID.randomUUID())
                .estadoReserva(estado)
                .reservado(estado == EReservaEstado.CONFIRMADA)
                .montoTotal(10000.0)
                .fechaInicio(inicio)
                .fechaFin(inicio)
                .fechaCreacion(LocalDateTime.now().minusDays(1))
                .cliente(cliente(true))
                .recursos(new ArrayList<>())
                .pagosReservaaa(pago)
                .build();
        if (pago != null) pago.setReserva(reserva);
        return reserva;
    }

    private CancelarReservaDTO cancelacion(ReservaEntity reserva, UUID clientePublicId) {
        return CancelarReservaDTO.builder()
                .publicId(reserva.getPublicId())
                .clientePublicId(clientePublicId)
                .fechaInicio(reserva.getFechaInicio())
                .fechaFin(reserva.getFechaFin())
                .cancelarCocherasAsociadas(false)
                .build();
    }
}
