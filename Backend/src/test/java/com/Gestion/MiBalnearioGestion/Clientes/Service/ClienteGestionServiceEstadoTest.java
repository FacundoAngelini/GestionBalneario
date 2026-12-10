package com.Gestion.MiBalnearioGestion.Clientes.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.EAccionCliente;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ETipoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.SolicitudClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.FotoDniSolicitudRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Mapper.ClienteMapper;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.dto.CambioEstadoClienteDTO;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosCuentaClienteEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.IUsuarioService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Baja y reactivación de la cuenta de un cliente, con mail tras el commit. Sin base de datos:
 * el mail se programa con notificador.despuesDelCommit; se captura la acción y se ejecuta a mano.
 */
@ExtendWith(MockitoExtension.class)
class ClienteGestionServiceEstadoTest {

    @Mock private ClientesRepository clienteRepository;
    @Mock private CredencialRepositorio credencialRepositorio;
    @Mock private ReservaRepository reservaRepository;
    @Mock private IUsuarioService usuarioService;
    @Mock private ClienteMapper clienteMapper;
    @Mock private ClienteAuditoria auditoria;
    @Mock private Notificador notificador;
    @Mock private EmailService emailService;
    @Mock private SolicitudClienteRepository solicitudRepository;
    @Mock private ActorActual actorActual;
    @Mock private FotoDniSolicitudRepository fotoDniRepository;

    @InjectMocks private ClienteGestionService servicio;

    private static final UUID ID = UUID.randomUUID();
    private static final String EMAIL = "mgomez@example.com";
    private static final DatosCuentaClienteEmail DATOS = new DatosCuentaClienteEmail(EMAIL, "María", "mgomez");

    @Test
    void bajaPorElPersonalDesactivaLaCuentaYAvisaTrasElCommit() {
        ClienteEntity cliente = cliente(true);
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente));
        sinReservasActivas();

        servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(false, "  Pedido por gerencia  "));

        assertFalse(cliente.isEstado());
        verify(usuarioService).desactivarCuenta(cliente.getUsuario());
        verify(auditoria).registrar(cliente, EAccionCliente.BAJA, "Pedido por gerencia", "Baja realizada por el personal");
        verifyNoInteractions(emailService);

        accionProgramada("cuenta de cliente dada de baja").run();
        verify(emailService).cuentaDadaDeBaja(DATOS, false);
    }

    @Test
    void bajaPropiaAvisaComoBajaPedidaPorElCliente() {
        ClienteEntity cliente = cliente(true);
        when(credencialRepositorio.findByNombreUsuario("mgomez"))
                .thenReturn(Optional.of(cliente.getUsuario().getCredencial()));
        sinReservasActivas();

        servicio.darseDeBaja("mgomez", " Ya no vengo más ");

        assertFalse(cliente.isEstado());
        verify(auditoria).registrar(cliente, EAccionCliente.BAJA, "Ya no vengo más", "Baja pedida por el cliente");
        accionProgramada("cuenta de cliente dada de baja").run();
        verify(emailService).cuentaDadaDeBaja(DATOS, true);
    }

    @Test
    void bajaConUnCambioDeDniPendienteLoRechazaYBorraLasFotos() {
        ClienteEntity cliente = cliente(true);
        cliente.setId(7L);
        SolicitudClienteEntity pendiente = SolicitudClienteEntity.builder().id(40L)
                .tipo(ETipoSolicitud.CAMBIO_DNI).estado(EEstadoSolicitud.PENDIENTE).cliente(cliente).dniSolicitado(30999888).build();
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente));
        sinReservasActivas();
        when(solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(7L, ETipoSolicitud.CAMBIO_DNI, EEstadoSolicitud.PENDIENTE))
                .thenReturn(Optional.of(pendiente));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("gerente1", null));

        servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(false, "Pedido por gerencia"));

        assertEquals(EEstadoSolicitud.RECHAZADA, pendiente.getEstado());
        assertEquals(ClienteGestionService.MOTIVO_CAMBIO_DNI_POR_BAJA, pendiente.getMotivoRechazo());
        verify(solicitudRepository).save(pendiente);
        verify(fotoDniRepository).borrarDeLaSolicitud(40L);
        // Un solo mail: el de la baja
        accionProgramada("cuenta de cliente dada de baja").run();
        verify(emailService).cuentaDadaDeBaja(DATOS, false);
        verifyNoMoreInteractions(emailService);
    }

    @Test
    void bajaSinCambioDeDniPendienteNoBorraFotos() {
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente(true)));
        sinReservasActivas();

        servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(false, "Pedido por gerencia"));

        verifyNoInteractions(fotoDniRepository);
    }

    @Test
    void bajaConReservasActivasSeRechazaSinMail() {
        ClienteEntity cliente = cliente(true);
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente));
        when(reservaRepository.findByCliente_PublicIdAndEstadoReservaIn(eq(ID), anyCollection()))
                .thenReturn(List.of(mock(ReservaEntity.class)));

        assertThrows(AccionInvalidaException.class,
                () -> servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(false, "Motivo de baja")));

        assertTrue(cliente.isEstado());
        verify(usuarioService, never()).desactivarCuenta(any());
        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void bajaDeUnaCuentaYaDadaDeBajaSeRechazaSinMail() {
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente(false)));

        assertThrows(DatosInvalidoException.class,
                () -> servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(false, "Motivo de baja")));

        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void reactivacionHabilitaLaCuentaYAvisaTrasElCommit() {
        ClienteEntity cliente = cliente(false);
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente));

        servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(true, "Volvió a pedirla"));

        assertTrue(cliente.isEstado());
        verify(usuarioService).reactivarCuenta(cliente.getUsuario());
        verify(auditoria).registrar(cliente, EAccionCliente.REACTIVADO, "Volvió a pedirla", "Cuenta reactivada por el personal");
        verifyNoInteractions(emailService);

        accionProgramada("cuenta de cliente reactivada").run();
        verify(emailService).cuentaReactivada(DATOS);
    }

    @Test
    void reactivarDesdeLaFichaApruebaLaSolicitudPendienteConUnSoloMail() {
        ClienteEntity cliente = cliente(false);
        cliente.setId(7L);
        SolicitudClienteEntity pendiente = SolicitudClienteEntity.builder()
                .tipo(ETipoSolicitud.REACTIVACION).estado(EEstadoSolicitud.PENDIENTE).cliente(cliente).build();
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente));
        when(solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(7L, ETipoSolicitud.REACTIVACION, EEstadoSolicitud.PENDIENTE))
                .thenReturn(Optional.of(pendiente));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("gerente1", null));

        servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(true, "Volvió a pedirla"));

        assertEquals(EEstadoSolicitud.APROBADA, pendiente.getEstado());
        assertEquals("gerente1", pendiente.getRevisorUsuario());
        assertNotNull(pendiente.getFechaResolucion());
        verify(solicitudRepository).save(pendiente);
        accionProgramada("cuenta de cliente reactivada").run();
        verify(emailService, times(1)).cuentaReactivada(DATOS);
    }

    @Test
    void reactivarUnClienteActivoSeRechazaSinMail() {
        when(clienteRepository.findByPublicId(ID)).thenReturn(Optional.of(cliente(true)));

        assertThrows(DatosInvalidoException.class,
                () -> servicio.cambiarEstado(ID, new CambioEstadoClienteDTO(true, "Volvió a pedirla")));

        verify(usuarioService, never()).reactivarCuenta(any());
        verifyNoInteractions(notificador, emailService);
    }

    // ---------------------------------------------------------------

    private void sinReservasActivas() {
        when(reservaRepository.findByCliente_PublicIdAndEstadoReservaIn(eq(ID), anyCollection())).thenReturn(List.of());
    }

    private Runnable accionProgramada(String descripcion) {
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador, times(1)).despuesDelCommit(eq(descripcion), captor.capture());
        return captor.getValue();
    }

    private static ClienteEntity cliente(boolean activo) {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCredencial(CredencialEntity.builder().nombreUsuario("mgomez").enabled(activo).usuario(usuario).build());
        ClienteEntity cliente = ClienteEntity.builder()
                .publicId(ID).email(EMAIL).nombre("María").apellido("Gómez").estado(activo).usuario(usuario).build();
        usuario.setCliente(cliente);
        return cliente;
    }
}
