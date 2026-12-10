package com.Gestion.MiBalnearioGestion.Clientes.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.*;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.FotoDniSolicitudRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Clientes.dto.FotoDniDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudCambioDniDTO;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosSolicitudEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Solicitud de cambio de DNI (G.3), sin base de datos. El mail se programa con
 * notificador.despuesDelCommit: se captura la acción y se ejecuta a mano.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SolicitudCambioDniServiceTest {

    @Mock private ClientesRepository clienteRepository;
    @Mock private SolicitudClienteRepository solicitudRepository;
    @Mock private FotoDniSolicitudRepository fotoRepository;
    @Mock private ClienteAuditoria auditoria;
    @Mock private ActorActual actorActual;
    @Mock private Notificador notificador;
    @Mock private EmailService emailService;

    @InjectMocks private SolicitudCambioDniService servicio;

    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-', '1', '.', '7'};
    private static final int DNI_ACTUAL = 30111222;
    private static final int DNI_NUEVO = 30999888;
    private static final UUID SOLICITUD_ID = UUID.randomUUID();

    private ClienteEntity cliente;

    @BeforeEach
    void preparar() {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCredencial(CredencialEntity.builder().nombreUsuario("mgomez").enabled(true).usuario(usuario).build());
        cliente = ClienteEntity.builder().id(7L).publicId(UUID.randomUUID()).nombre("María").apellido("Gómez")
                .dni(DNI_ACTUAL).email("mgomez@example.com").estado(true).usuario(usuario).build();
        usuario.setCliente(cliente);

        when(clienteRepository.findByUsuario_Credencial_NombreUsuario("mgomez")).thenReturn(Optional.of(cliente));
        when(clienteRepository.bloquearPorId(7L)).thenReturn(Optional.of(cliente));
        when(clienteRepository.findByDni(anyInt())).thenReturn(Optional.empty());
        when(solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(anyLong(), any(), any())).thenReturn(Optional.empty());
        when(solicitudRepository.save(any())).thenAnswer(i -> {
            SolicitudClienteEntity s = i.getArgument(0);
            if (s.getId() == null) s.setId(99L);
            if (s.getPublicId() == null) s.setPublicId(SOLICITUD_ID);
            return s;
        });
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("gerente1", null));
    }

    // ---- Pedido ----

    @Test
    void creaLaPendienteConLasDosFotosYLaAuditaSinMail() {
        SolicitudCambioDniDTO dto = servicio.solicitar("mgomez", DNI_NUEVO, "  Me equivoqué al registrarme ",
                foto("frente", "frente.jpg", JPG), foto("dorso", "dorso.png", PNG));

        assertEquals(EEstadoSolicitud.PENDIENTE, dto.estado());
        assertEquals(DNI_NUEVO, dto.dniSolicitado());
        assertEquals(DNI_ACTUAL, cliente.getDni(), "el DNI no cambia hasta que se aprueba");
        verify(clienteRepository).bloquearPorId(7L);

        ArgumentCaptor<SolicitudClienteEntity> solicitud = ArgumentCaptor.forClass(SolicitudClienteEntity.class);
        verify(solicitudRepository).save(solicitud.capture());
        assertEquals(ETipoSolicitud.CAMBIO_DNI, solicitud.getValue().getTipo());
        assertEquals("Me equivoqué al registrarme", solicitud.getValue().getComentario());

        ArgumentCaptor<FotoDniSolicitudEntity> fotos = ArgumentCaptor.forClass(FotoDniSolicitudEntity.class);
        verify(fotoRepository, times(2)).save(fotos.capture());
        FotoDniSolicitudEntity frente = fotos.getAllValues().get(0);
        FotoDniSolicitudEntity dorso = fotos.getAllValues().get(1);
        assertEquals(ELadoDni.FRENTE, frente.getLado());
        assertEquals("image/jpeg", frente.getTipoContenido(), "tipo real por firma");
        assertArrayEquals(JPG, frente.getContenido());
        assertEquals(JPG.length, frente.getTamanio());
        assertEquals(ELadoDni.DORSO, dorso.getLado());
        assertEquals("image/png", dorso.getTipoContenido());

        verify(auditoria).registrar(cliente, EAccionCliente.SOLICITUD_CAMBIO_DNI,
                "Me equivoqué al registrarme", "Solicitud de cambio de DNI desde el perfil");
        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void unaSolaPendientePorCliente() {
        when(solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(7L, ETipoSolicitud.CAMBIO_DNI, EEstadoSolicitud.PENDIENTE))
                .thenReturn(Optional.of(solicitud(EEstadoSolicitud.PENDIENTE)));

        assertThrows(ConflictoException.class, () -> pedir(DNI_NUEVO));
        sinGuardar();
    }

    @Test
    void unDniUsadoPorOtroClienteEs409() {
        ClienteEntity otro = ClienteEntity.builder().id(8L).dni(DNI_NUEVO).build();
        when(clienteRepository.findByDni(DNI_NUEVO)).thenReturn(Optional.of(otro));

        assertThrows(ConflictoException.class, () -> pedir(DNI_NUEVO));
        sinGuardar();
    }

    @Test
    void elMismoDniQueYaTieneSeRechaza() {
        when(clienteRepository.findByDni(DNI_ACTUAL)).thenReturn(Optional.of(cliente));
        assertThrows(AccionInvalidaException.class, () -> pedir(DNI_ACTUAL));
        sinGuardar();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 999_999, 100_000_000, -5})
    void dniConFormatoInvalidoEs400(int dni) {
        assertThrows(DatosInvalidoException.class, () -> pedir(dni));
        sinGuardar();
    }

    @Test
    void dniFaltanteEs400() {
        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class, () -> servicio.solicitar(
                "mgomez", null, null, foto("frente", "f.jpg", JPG), foto("dorso", "d.jpg", JPG)));
        assertEquals("el DNI es obligatorio", ex.getMessage());
    }

    @Test
    void unPdfRenombradoComoJpgSeRechazaPorSuFirma() {
        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class, () -> servicio.solicitar(
                "mgomez", DNI_NUEVO, null, foto("frente", "frente.jpg", JPG), foto("dorso", "dorso.jpg", PDF)));
        assertEquals("la foto del dorso no es una imagen JPG, PNG o WEBP", ex.getMessage());
        sinGuardar();
        verify(clienteRepository, never()).bloquearPorId(anyLong());
    }

    @Test
    void sinLaFotoDelFrenteEs400() {
        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class, () -> servicio.solicitar(
                "mgomez", DNI_NUEVO, null, null, foto("dorso", "dorso.jpg", JPG)));
        assertEquals("no se recibió la foto del frente del DNI", ex.getMessage());
        sinGuardar();
    }

    @Test
    void unaFotoDeMasDe5MbSeRechaza() {
        byte[] grande = java.util.Arrays.copyOf(JPG, 5 * 1024 * 1024 + 1);
        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class, () -> servicio.solicitar(
                "mgomez", DNI_NUEVO, null, foto("frente", "f.jpg", grande), foto("dorso", "d.jpg", JPG)));
        assertEquals("la foto del frente supera los 5 MB", ex.getMessage());
        sinGuardar();
    }

    @Test
    void comentarioDeMasDe300Es400() {
        assertThrows(DatosInvalidoException.class, () -> servicio.solicitar("mgomez", DNI_NUEVO, "x".repeat(301),
                foto("frente", "f.jpg", JPG), foto("dorso", "d.jpg", JPG)));
        sinGuardar();
    }

    @Test
    void ultimaDevuelveLaMasNuevaSinFotos() {
        SolicitudClienteEntity rechazada = solicitud(EEstadoSolicitud.RECHAZADA);
        rechazada.setMotivoRechazo("Foto borrosa");
        when(solicitudRepository.findFirstByCliente_IdAndTipoOrderByFechaSolicitudDescIdDesc(7L, ETipoSolicitud.CAMBIO_DNI))
                .thenReturn(Optional.of(rechazada));

        SolicitudCambioDniDTO dto = servicio.ultima("mgomez").orElseThrow();

        assertEquals(EEstadoSolicitud.RECHAZADA, dto.estado());
        assertEquals("Foto borrosa", dto.motivoRechazo());
    }

    // ---- Fotos ----

    @Test
    void laFotoDeUnaPendienteSaleConSuTipoReal() {
        when(solicitudRepository.findByPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud(EEstadoSolicitud.PENDIENTE)));
        when(fotoRepository.findBySolicitud_PublicIdAndLado(SOLICITUD_ID, ELadoDni.DORSO)).thenReturn(Optional.of(
                FotoDniSolicitudEntity.builder().lado(ELadoDni.DORSO).tipoContenido("image/png").contenido(PNG).build()));

        FotoDniDTO foto = servicio.foto(SOLICITUD_ID, ELadoDni.DORSO);

        assertArrayEquals(PNG, foto.contenido());
        assertEquals("image/png", foto.tipoContenido());
    }

    @Test
    void lasFotosDeUnaResueltaYaNoEstan() {
        when(solicitudRepository.findByPublicId(SOLICITUD_ID)).thenReturn(Optional.of(solicitud(EEstadoSolicitud.APROBADA)));
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.foto(SOLICITUD_ID, ELadoDni.FRENTE));
        verifyNoInteractions(fotoRepository);
    }

    @Test
    void unaReactivacionNoTieneFotos() {
        SolicitudClienteEntity reactivacion = solicitud(EEstadoSolicitud.PENDIENTE);
        reactivacion.setTipo(ETipoSolicitud.REACTIVACION);
        when(solicitudRepository.findByPublicId(SOLICITUD_ID)).thenReturn(Optional.of(reactivacion));
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.foto(SOLICITUD_ID, ELadoDni.FRENTE));
    }

    // ---- Aprobar ----

    @Test
    void aprobarCambiaElDniBorraLasFotosAuditaYAvisaTrasElCommit() {
        EmpleadoEntity empleado = EmpleadoEntity.builder().nombre("Ana").apellido("Pérez").build();
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("aperez", empleado));
        SolicitudClienteEntity solicitud = solicitud(EEstadoSolicitud.PENDIENTE);

        servicio.aprobar(solicitud);

        assertEquals(DNI_NUEVO, cliente.getDni());
        verify(clienteRepository).save(cliente);
        assertEquals(EEstadoSolicitud.APROBADA, solicitud.getEstado());
        assertEquals(DNI_ACTUAL, solicitud.getDniAnterior());
        assertEquals("aperez", solicitud.getRevisorUsuario());
        assertNull(solicitud.getMotivoRechazo());
        verify(fotoRepository).borrarDeLaSolicitud(1L);
        verify(auditoria).registrar(cliente, EAccionCliente.DNI_CAMBIADO, null, "DNI cambiado por solicitud del cliente");
        verifyNoInteractions(emailService);

        ArgumentCaptor<Runnable> accion = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador).despuesDelCommit(eq("cambio de DNI aprobado"), accion.capture());
        accion.getValue().run();
        verify(emailService).cambioDniAprobado(new DatosSolicitudEmail("mgomez@example.com", "María", "mgomez", null));
    }

    @Test
    void aprobarConElDniYaUsadoPorOtroEs409YNoCambiaNada() {
        when(clienteRepository.findByDni(DNI_NUEVO)).thenReturn(Optional.of(ClienteEntity.builder().id(8L).build()));
        SolicitudClienteEntity solicitud = solicitud(EEstadoSolicitud.PENDIENTE);

        assertThrows(ConflictoException.class, () -> servicio.aprobar(solicitud));

        assertEquals(DNI_ACTUAL, cliente.getDni());
        assertEquals(EEstadoSolicitud.PENDIENTE, solicitud.getEstado());
        verifyNoInteractions(fotoRepository, notificador);
    }

    @Test
    void aprobarConElClienteDeBajaEs409() {
        cliente.setEstado(false);
        assertThrows(ConflictoException.class, () -> servicio.aprobar(solicitud(EEstadoSolicitud.PENDIENTE)));
        assertEquals(DNI_ACTUAL, cliente.getDni());
        verifyNoInteractions(fotoRepository, notificador);
    }

    @Test
    void aprobarUnDniPedidoInvalidoEs409() {
        SolicitudClienteEntity solicitud = solicitud(EEstadoSolicitud.PENDIENTE);
        solicitud.setDniSolicitado(123);
        assertThrows(ConflictoException.class, () -> servicio.aprobar(solicitud));
        assertEquals(DNI_ACTUAL, cliente.getDni());
    }

    // ---------------------------------------------------------------

    private void pedir(int dni) {
        servicio.solicitar("mgomez", dni, null, foto("frente", "frente.jpg", JPG), foto("dorso", "dorso.jpg", JPG));
    }

    private void sinGuardar() {
        verify(solicitudRepository, never()).save(any());
        verify(fotoRepository, never()).save(any());
        verifyNoInteractions(auditoria);
    }

    private static MockMultipartFile foto(String parte, String nombre, byte[] contenido) {
        // El content-type que manda el navegador no se usa: se decide por la firma
        return new MockMultipartFile(parte, nombre, "image/jpeg", contenido);
    }

    private SolicitudClienteEntity solicitud(EEstadoSolicitud estado) {
        return SolicitudClienteEntity.builder().id(1L).publicId(SOLICITUD_ID).tipo(ETipoSolicitud.CAMBIO_DNI)
                .estado(estado).cliente(cliente).fechaSolicitud(LocalDateTime.now()).dniSolicitado(DNI_NUEVO).build();
    }
}
