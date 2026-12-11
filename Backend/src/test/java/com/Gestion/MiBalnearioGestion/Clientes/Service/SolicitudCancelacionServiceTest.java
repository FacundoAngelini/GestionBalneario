package com.Gestion.MiBalnearioGestion.Clientes.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.*;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Clientes.dto.PedidoCancelacionDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudReservaDTO;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IReservaCobroServicio;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.CarpaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.CobroResumenDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.RecursoResumenDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.SolicitudCancelacionDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaServicio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Solicitud de cancelación de una reserva pagada (ADR 0017), sin base de datos. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SolicitudCancelacionServiceTest {

    @Mock private SolicitudClienteRepository solicitudRepository;
    @Mock private IReservaServicio reservaServicio;
    @Mock private IReservaCobroServicio cobroServicio;
    @Mock private ActorActual actorActual;

    @InjectMocks private SolicitudCancelacionService servicio;

    private static final PedidoCancelacionDTO PEDIDO = new PedidoCancelacionDTO("  Cambio de planes  ", null);

    private ReservaEntity reserva;

    @BeforeEach
    void preparar() {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCredencial(CredencialEntity.builder().nombreUsuario("mgomez").usuario(usuario).build());
        ClienteEntity cliente = ClienteEntity.builder().id(7L).publicId(UUID.randomUUID()).usuario(usuario).build();
        reserva = pagada(1L, cliente, "Carpa 12", 20000);
        conReservas(reserva);
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("gerente1", null));
    }

    // ---- Pedir ----

    @Test
    void unaReservaPagadaYLejanaCreaLaPendienteSinTocarLaReserva() {
        SolicitudCancelacionDTO dto = servicio.solicitar("mgomez", reserva.getPublicId(), PEDIDO);

        ArgumentCaptor<SolicitudClienteEntity> guardada = ArgumentCaptor.forClass(SolicitudClienteEntity.class);
        verify(solicitudRepository).save(guardada.capture());
        assertEquals(ETipoSolicitud.CANCELACION_RESERVA, guardada.getValue().getTipo());
        assertEquals(EEstadoSolicitud.PENDIENTE, guardada.getValue().getEstado());
        assertSame(reserva, guardada.getValue().getReserva());
        assertSame(reserva.getCliente(), guardada.getValue().getCliente());
        assertEquals("Cambio de planes", guardada.getValue().getComentario());
        assertEquals(EEstadoSolicitud.PENDIENTE, dto.estado());
        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        assertEquals(EestadoPago.PAGADO, reserva.getPagosReservaaa().getEestadoPago());
        verifyNoInteractions(cobroServicio);
    }

    @Test
    void laReservaDeOtroClienteRespondeComoInexistente() {
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.solicitar("otro", reserva.getPublicId(), PEDIDO));
        verify(solicitudRepository, never()).save(any());
    }

    @Test
    void sinPagarNoHaySolicitud() {
        reserva.getPagosReservaaa().setEestadoPago(EestadoPago.PENDIENTE);
        rechazaConAccionInvalida();
        reserva.setPagosReservaaa(null);
        rechazaConAccionInvalida();
    }

    @Test
    void unaReservaCanceladaNoSePide() {
        reserva.setEstadoReserva(EReservaEstado.CANCELADA);
        rechazaConAccionInvalida();
    }

    @Test
    void conMenosDe48HorasSeRechaza() {
        reserva.setFechaInicio(LocalDate.now().plusDays(1));
        rechazaConAccionInvalida();
    }

    @Test
    void elPlazoLlegaJustoHasta48HorasAntesDelComienzoDelDia() {
        LocalDate inicio = LocalDate.of(2027, 1, 20);
        assertTrue(ReservaServicio.enPlazoParaCancelar(inicio, inicio.minusDays(2).atStartOfDay()));
        assertFalse(ReservaServicio.enPlazoParaCancelar(inicio, inicio.minusDays(2).atStartOfDay().plusSeconds(1)));
    }

    @Test
    void conUnaPendienteEs409() {
        conSolicitudes(solicitud(reserva, EEstadoSolicitud.PENDIENTE));
        assertThrows(ConflictoException.class, () -> servicio.solicitar("mgomez", reserva.getPublicId(), PEDIDO));
        verify(solicitudRepository, never()).save(any());
    }

    @Test
    void despuesDeUnRechazoNoSePuedeVolverAPedir() {
        conSolicitudes(solicitud(reserva, EEstadoSolicitud.RECHAZADA));
        rechazaConAccionInvalida();
    }

    @Test
    void siQuedaUnaCocheraSinAlojamientoHayQueConfirmarlo() {
        conReservas(reserva, pagada(2L, reserva.getCliente(), "Cochera 3", 5000));
        rechazaConAccionInvalida();

        servicio.solicitar("mgomez", reserva.getPublicId(), new PedidoCancelacionDTO(" ", true));
        ArgumentCaptor<SolicitudClienteEntity> guardada = ArgumentCaptor.forClass(SolicitudClienteEntity.class);
        verify(solicitudRepository).save(guardada.capture());
        assertNull(guardada.getValue().getComentario());
    }

    // ---- Aprobar ----

    @Test
    void aprobarCancelaConDevolucionYResuelveTambienLaDeLaCochera() {
        ReservaEntity cochera = pagada(2L, reserva.getCliente(), "Cochera 3", 5000);
        SolicitudClienteEntity propia = solicitud(reserva, EEstadoSolicitud.PENDIENTE);
        SolicitudClienteEntity deLaCochera = solicitud(cochera, EEstadoSolicitud.PENDIENTE);
        when(cobroServicio.cancelarConDevolucion(eq(reserva.getPublicId()), anyString())).thenReturn(List.of(reserva, cochera));
        conSolicitudes(propia, deLaCochera);

        servicio.aprobar(propia);

        assertEquals(EEstadoSolicitud.APROBADA, propia.getEstado());
        assertEquals(EEstadoSolicitud.APROBADA, deLaCochera.getEstado());
        assertEquals("gerente1", propia.getRevisorUsuario());
    }

    @Test
    void siNoSePuedeCancelarLaSolicitudSiguePendiente() {
        SolicitudClienteEntity propia = solicitud(reserva, EEstadoSolicitud.PENDIENTE);
        when(cobroServicio.cancelarConDevolucion(any(), anyString())).thenThrow(new ConflictoException("La reserva ya empezó"));

        assertThrows(ConflictoException.class, () -> servicio.aprobar(propia));
        assertTrue(propia.estaPendiente());
    }

    // ---- Detalle ----

    @Test
    void elDetallePendienteSumaLasCocherasPagadas() {
        ReservaDTO cochera = new ReservaDTO();
        cochera.setRecursosDetalle(List.of(new RecursoResumenDTO(UUID.randomUUID(), "Cochera 3", null)));
        cochera.setCobro(new CobroResumenDTO(5000.0, 0.0, MetodoPago.EFECTIVO, null, null));
        when(reservaServicio.listarCocherasDependientes(reserva.getPublicId())).thenReturn(List.of(cochera));

        SolicitudReservaDTO pendiente = servicio.detalle(solicitud(reserva, EEstadoSolicitud.PENDIENTE));
        assertEquals(List.of("Carpa 12"), pendiente.recursos());
        assertEquals(List.of("Cochera 3"), pendiente.cocherasAsociadas());
        assertEquals(25000.0, pendiente.monto());

        SolicitudReservaDTO resuelta = servicio.detalle(solicitud(reserva, EEstadoSolicitud.RECHAZADA));
        assertEquals(List.of(), resuelta.cocherasAsociadas());
        assertEquals(20000.0, resuelta.monto());
    }

    private void rechazaConAccionInvalida() {
        assertThrows(AccionInvalidaException.class, () -> servicio.solicitar("mgomez", reserva.getPublicId(), PEDIDO));
        verify(solicitudRepository, never()).save(any());
    }

    private void conReservas(ReservaEntity... reservas) {
        when(reservaServicio.bloquearConCocheras(reserva.getPublicId())).thenReturn(List.of(reservas));
    }

    private void conSolicitudes(SolicitudClienteEntity... solicitudes) {
        when(solicitudRepository.findByReserva_IdInOrderByIdAsc(anyCollection())).thenReturn(List.of(solicitudes));
    }

    private static SolicitudClienteEntity solicitud(ReservaEntity reserva, EEstadoSolicitud estado) {
        return SolicitudClienteEntity.builder().tipo(ETipoSolicitud.CANCELACION_RESERVA).estado(estado)
                .cliente(reserva.getCliente()).reserva(reserva).build();
    }

    private static ReservaEntity pagada(Long id, ClienteEntity cliente, String recurso, double monto) {
        ReservaEntity reserva = ReservaEntity.builder().publicId(UUID.randomUUID()).estadoReserva(EReservaEstado.CONFIRMADA)
                .fechaInicio(LocalDate.now().plusDays(10)).fechaFin(LocalDate.now().plusDays(11)).cliente(cliente)
                .recursos(new ArrayList<>(List.of(CarpaEntity.builder().nombre(recurso).build()))).build();
        reserva.setId(id);
        reserva.setPagosReservaaa(PagoReservaEntity.builder().eestadoPago(EestadoPago.PAGADO)
                .metodoPago(MetodoPago.MERCADO_PAGO).monto(monto).reserva(reserva).build());
        return reserva;
    }
}
