package com.Gestion.MiBalnearioGestion.Clientes.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.*;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.FotoDniSolicitudRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudClienteDTO;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosSolicitudEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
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
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Solicitud de reactivación (G.2), sin base de datos. El mail se programa con
 * notificador.despuesDelCommit: se captura la acción y se ejecuta a mano.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SolicitudClienteServiceTest {

    @Mock private CredencialRepositorio credencialRepositorio;
    @Mock private ClientesRepository clienteRepository;
    @Mock private SolicitudClienteRepository solicitudRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private ClienteGestionService clienteGestionService;
    @Mock private ClienteAuditoria auditoria;
    @Mock private ActorActual actorActual;
    @Mock private Notificador notificador;
    @Mock private EmailService emailService;
    @Mock private SolicitudCambioDniService cambioDniService;
    @Mock private SolicitudCancelacionService cancelacionService;
    @Mock private FotoDniSolicitudRepository fotoRepository;

    @InjectMocks private SolicitudClienteService servicio;

    private static final String CLAVE = "Segura2026!";
    private static final String HASH = "hash-real";
    private static final UUID SOLICITUD_ID = UUID.randomUUID();

    private ClienteEntity cliente;
    private CredencialEntity credencial;

    @BeforeEach
    void preparar() {
        UsuarioEntity usuario = new UsuarioEntity();
        credencial = CredencialEntity.builder().nombreUsuario("mgomez").contrasenia(HASH).enabled(false).usuario(usuario).build();
        cliente = ClienteEntity.builder().id(7L).publicId(UUID.randomUUID()).nombre("María").apellido("Gómez")
                .dni(30111222).email("mgomez@example.com").estado(false).usuario(usuario).build();
        usuario.setCredencial(credencial);
        usuario.setCliente(cliente);

        when(credencialRepositorio.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencial));
        when(passwordEncoder.matches(CLAVE, HASH)).thenReturn(true);
        when(clienteRepository.bloquearPorId(7L)).thenReturn(Optional.of(cliente));
        when(solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(anyLong(), any(), any())).thenReturn(Optional.empty());
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("gerente1", null));
    }

    // ---- Pedido ----

    @Test
    void conCredencialesCorrectasCreaLaPendienteYLaAudita() {
        servicio.solicitarReactivacion("mgomez", CLAVE, "  Quiero volver  ");

        ArgumentCaptor<SolicitudClienteEntity> captor = ArgumentCaptor.forClass(SolicitudClienteEntity.class);
        verify(solicitudRepository).save(captor.capture());
        SolicitudClienteEntity guardada = captor.getValue();
        assertEquals(ETipoSolicitud.REACTIVACION, guardada.getTipo());
        assertEquals(EEstadoSolicitud.PENDIENTE, guardada.getEstado());
        assertEquals("Quiero volver", guardada.getComentario());
        assertSame(cliente, guardada.getCliente());
        verify(auditoria).registrarComo(cliente, EAccionCliente.SOLICITUD_REACTIVACION, "mgomez",
                "Quiero volver", "Solicitud de reactivación desde el ingreso");
        verifyNoInteractions(notificador);
    }

    @Test
    void usuarioInexistenteYContraseniaIncorrectaRespondenLoMismo() {
        when(credencialRepositorio.findByNombreUsuario("nadie")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hash-ficticio");

        BadCredentialsException inexistente = assertThrows(BadCredentialsException.class,
                () -> servicio.solicitarReactivacion("nadie", CLAVE, null));
        BadCredentialsException claveMal = assertThrows(BadCredentialsException.class,
                () -> servicio.solicitarReactivacion("mgomez", "otra", null));

        assertEquals(inexistente.getMessage(), claveMal.getMessage());
        // También con usuario inexistente se compara una contraseña (mismo tiempo de respuesta)
        verify(passwordEncoder).matches(CLAVE, "hash-ficticio");
        verify(solicitudRepository, never()).save(any());
        verifyNoInteractions(auditoria);
    }

    @Test
    void cuentaActivaNoGeneraSolicitud() {
        cliente.setEstado(true);
        assertThrows(AccionInvalidaException.class, () -> servicio.solicitarReactivacion("mgomez", CLAVE, null));
        verify(solicitudRepository, never()).save(any());
    }

    @Test
    void cuentaDeEmpleadoNoGeneraSolicitud() {
        credencial.getUsuario().setCliente(null);
        assertThrows(AccionInvalidaException.class, () -> servicio.solicitarReactivacion("mgomez", CLAVE, null));
        verify(solicitudRepository, never()).save(any());
    }

    @Test
    void unaSolaPendientePorCuenta() {
        when(solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(7L, ETipoSolicitud.REACTIVACION, EEstadoSolicitud.PENDIENTE))
                .thenReturn(Optional.of(solicitud(EEstadoSolicitud.PENDIENTE)));

        assertThrows(ConflictoException.class, () -> servicio.solicitarReactivacion("mgomez", CLAVE, null));
        verify(clienteRepository).bloquearPorId(7L);
        verify(solicitudRepository, never()).save(any());
    }

    @Test
    void conTresRechazadasEnTreintaDiasNoAceptaMas() {
        when(solicitudRepository.countByCliente_IdAndTipoAndEstadoAndFechaResolucionAfter(
                eq(7L), eq(ETipoSolicitud.REACTIVACION), eq(EEstadoSolicitud.RECHAZADA), any()))
                .thenReturn(3L);

        assertThrows(AccionInvalidaException.class, () -> servicio.solicitarReactivacion("mgomez", CLAVE, null));
        verify(solicitudRepository, never()).save(any());

        ArgumentCaptor<LocalDateTime> desde = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(solicitudRepository).countByCliente_IdAndTipoAndEstadoAndFechaResolucionAfter(
                eq(7L), any(), any(), desde.capture());
        assertTrue(desde.getValue().isBefore(LocalDateTime.now().minusDays(29)));
    }

    @Test
    void conDosRechazadasTodaviaPuedePedirla() {
        when(solicitudRepository.countByCliente_IdAndTipoAndEstadoAndFechaResolucionAfter(anyLong(), any(), any(), any()))
                .thenReturn(2L);
        servicio.solicitarReactivacion("mgomez", CLAVE, null);
        verify(solicitudRepository).save(any());
    }

    // ---- Aprobar ----

    @Test
    void aprobarUsaLaReactivacionExistente() {
        SolicitudClienteEntity solicitud = solicitud(EEstadoSolicitud.PENDIENTE);
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud));

        servicio.aprobar(SOLICITUD_ID);

        verify(clienteGestionService).reactivar(cliente, "Solicitud del cliente aprobada",
                "Cuenta reactivada por solicitud del cliente");
        // El mail de cuenta reactivada lo programa la reactivación: acá no se manda otro
        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void aprobarUnaYaResueltaEs409() {
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud(EEstadoSolicitud.RECHAZADA)));
        assertThrows(ConflictoException.class, () -> servicio.aprobar(SOLICITUD_ID));
        verifyNoInteractions(clienteGestionService);
    }

    @Test
    void aprobarConElClienteYaActivoEs409() {
        cliente.setEstado(true);
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud(EEstadoSolicitud.PENDIENTE)));
        assertThrows(ConflictoException.class, () -> servicio.aprobar(SOLICITUD_ID));
        verifyNoInteractions(clienteGestionService);
    }

    @Test
    void solicitudInexistenteEs404() {
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.empty());
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.aprobar(SOLICITUD_ID));
    }

    // ---- Rechazar ----

    @Test
    void rechazarGuardaRevisorYMotivoAuditaYAvisaTrasElCommit() {
        EmpleadoEntity empleado = EmpleadoEntity.builder().nombre("Ana").apellido("Pérez").build();
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("aperez", empleado));
        SolicitudClienteEntity solicitud = solicitud(EEstadoSolicitud.PENDIENTE);
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud));

        SolicitudClienteDTO dto = servicio.rechazar(SOLICITUD_ID, "  Deuda pendiente con el balneario ");

        assertEquals(EEstadoSolicitud.RECHAZADA, solicitud.getEstado());
        assertEquals("Deuda pendiente con el balneario", solicitud.getMotivoRechazo());
        assertEquals("aperez", solicitud.getRevisorUsuario());
        assertNotNull(solicitud.getFechaResolucion());
        assertEquals("Ana Pérez", dto.revisor());
        assertFalse(cliente.isEstado());
        verify(auditoria).registrar(cliente, EAccionCliente.SOLICITUD_RECHAZADA,
                "Deuda pendiente con el balneario", "Solicitud de reactivación rechazada");
        verifyNoInteractions(emailService);

        ArgumentCaptor<Runnable> accion = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador).despuesDelCommit(eq("solicitud de reactivación rechazada"), accion.capture());
        accion.getValue().run();
        verify(emailService).solicitudReactivacionRechazada(new DatosSolicitudEmail(
                "mgomez@example.com", "María", "mgomez", "Deuda pendiente con el balneario"));
    }

    @Test
    void rechazarUnaYaResueltaEs409SinMail() {
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud(EEstadoSolicitud.APROBADA)));
        assertThrows(ConflictoException.class, () -> servicio.rechazar(SOLICITUD_ID, "Motivo válido"));
        verifyNoInteractions(notificador, auditoria);
    }

    // ---- Cambio de DNI (G.3) ----

    @Test
    void aprobarUnCambioDeDniLoDelegaSinReactivar() {
        SolicitudClienteEntity solicitud = cambioDni(EEstadoSolicitud.PENDIENTE);
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud));

        servicio.aprobar(SOLICITUD_ID);

        verify(cambioDniService).aprobar(solicitud);
        verifyNoInteractions(clienteGestionService);
    }

    @Test
    void aprobarUnCambioDeDniYaResueltoEs409() {
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(cambioDni(EEstadoSolicitud.APROBADA)));
        assertThrows(ConflictoException.class, () -> servicio.aprobar(SOLICITUD_ID));
        verifyNoInteractions(cambioDniService);
    }

    @Test
    void rechazarUnCambioDeDniBorraLasFotosYAvisaConSuMail() {
        SolicitudClienteEntity solicitud = cambioDni(EEstadoSolicitud.PENDIENTE);
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud));

        SolicitudClienteDTO dto = servicio.rechazar(SOLICITUD_ID, " La foto no se lee ");

        assertEquals(EEstadoSolicitud.RECHAZADA, solicitud.getEstado());
        assertEquals(30111222, cliente.getDni(), "el DNI no cambia");
        assertFalse(dto.tieneFotos());
        verify(fotoRepository).borrarDeLaSolicitud(1L);
        verify(auditoria).registrar(cliente, EAccionCliente.SOLICITUD_RECHAZADA,
                "La foto no se lee", "Solicitud de cambio de DNI rechazada");

        ArgumentCaptor<Runnable> accion = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador).despuesDelCommit(eq("solicitud de cambio de DNI rechazada"), accion.capture());
        accion.getValue().run();
        verify(emailService).solicitudCambioDniRechazada(new DatosSolicitudEmail(
                "mgomez@example.com", "María", "mgomez", "La foto no se lee"));
        verify(emailService, never()).solicitudReactivacionRechazada(any());
    }

    @Test
    void rechazarUnaReactivacionNoTocaFotos() {
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud(EEstadoSolicitud.PENDIENTE)));
        servicio.rechazar(SOLICITUD_ID, "Motivo válido");
        verifyNoInteractions(fotoRepository);
    }

    @Test
    void elListadoMuestraElDniPedidoYFotosSoloMientrasEstaPendiente() {
        when(solicitudRepository.buscar(any(), any(), any())).thenReturn(java.util.List.of(
                cambioDni(EEstadoSolicitud.PENDIENTE), cambioDni(EEstadoSolicitud.RECHAZADA), solicitud(EEstadoSolicitud.PENDIENTE)));

        var lista = servicio.listar(null, null);

        assertEquals(30999888, lista.get(0).dniSolicitado());
        assertTrue(lista.get(0).tieneFotos());
        assertFalse(lista.get(1).tieneFotos());
        assertFalse(lista.get(2).tieneFotos());
        assertNull(lista.get(2).dniSolicitado());
    }

    // ---- Cancelación de una reserva pagada (ADR 0017) ----

    @Test
    void aprobarUnaCancelacionLaDelegaSinReactivarNiTocarElDni() {
        SolicitudClienteEntity pendiente = cancelacion();
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(pendiente));

        servicio.aprobar(SOLICITUD_ID);

        verify(cancelacionService).aprobar(pendiente);
        verifyNoInteractions(clienteGestionService, cambioDniService);
    }

    @Test
    void rechazarUnaCancelacionNoTocaLaReservaYAvisaConSuMail() {
        SolicitudClienteEntity pendiente = cancelacion();
        when(solicitudRepository.bloquearPorPublicId(SOLICITUD_ID)).thenReturn(Optional.of(pendiente));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("gerente1", null));

        servicio.rechazar(SOLICITUD_ID, "  La tarifa no admite cambios  ");

        assertEquals(EEstadoSolicitud.RECHAZADA, pendiente.getEstado());
        assertEquals(EReservaEstado.CONFIRMADA, pendiente.getReserva().getEstadoReserva());
        verify(auditoria).registrar(eq(cliente), eq(EAccionCliente.SOLICITUD_RECHAZADA),
                eq("La tarifa no admite cambios"), contains("cancelación de la reserva"));
        ArgumentCaptor<Runnable> accion = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador).despuesDelCommit(eq("solicitud de cancelación rechazada"), accion.capture());
        accion.getValue().run();
        verify(emailService).solicitudCancelacionRechazada(any(), eq("La tarifa no admite cambios"));
    }

    private SolicitudClienteEntity cancelacion() {
        SolicitudClienteEntity solicitud = solicitud(EEstadoSolicitud.PENDIENTE);
        solicitud.setTipo(ETipoSolicitud.CANCELACION_RESERVA);
        solicitud.setReserva(ReservaEntity.builder().publicId(UUID.randomUUID()).estadoReserva(EReservaEstado.CONFIRMADA)
                .cliente(cliente).fechaInicio(LocalDate.now().plusDays(9)).fechaFin(LocalDate.now().plusDays(9))
                .montoTotal(1000.0).recursos(new ArrayList<>()).build());
        return solicitud;
    }

    private SolicitudClienteEntity cambioDni(EEstadoSolicitud estado) {
        return SolicitudClienteEntity.builder().id(1L).publicId(SOLICITUD_ID).tipo(ETipoSolicitud.CAMBIO_DNI)
                .estado(estado).cliente(cliente).fechaSolicitud(LocalDateTime.now()).dniSolicitado(30999888).build();
    }

    private SolicitudClienteEntity solicitud(EEstadoSolicitud estado) {
        return SolicitudClienteEntity.builder().id(1L).publicId(SOLICITUD_ID).tipo(ETipoSolicitud.REACTIVACION)
                .estado(estado).cliente(cliente).fechaSolicitud(LocalDateTime.now()).build();
    }
}
